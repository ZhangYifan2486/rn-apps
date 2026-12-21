package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.example.javacustom.controller.*;
import com.example.javacustom.dto.*;
import com.example.javacustom.entity.*;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.mapper.AgentPreviewMapper;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.service.AgentPermissions.Grant;
import com.example.javacustom.service.AgentPermissions.Scope;
import com.example.javacustom.support.BusinessException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.example.javacustom.service.AgentPermissions.Action.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentBusinessTest {
    private final InventoryService inventory = mock(InventoryService.class);
    private final VisitorService visitors = mock(VisitorService.class);
    private final AgentPreviewMapper previews = mock(AgentPreviewMapper.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private AgentBusinessCatalog catalog;
    private AgentBusinessService business;
    private AgentPreviewService service;

    @BeforeEach
    void init() {
        catalog = new AgentBusinessCatalog(mock(PropertyController.class), mock(NfcDeviceController.class),
                mock(ProjectTaskController.class), mock(TodoController.class), mock(DatacenterController.class),
                mock(EmployeeManagementController.class), new InventoryController(inventory),
                mock(ProductController.class), new VisitorController(visitors, null, null));
        business = new AgentBusinessService(catalog, Validation.buildDefaultValidatorFactory().getValidator(),
                visitors, mock(TodoService.class), mock(PropertyFundService.class));
        AgentConfigService config = mock(AgentConfigService.class);
        AgentConfig enabled = new AgentConfig();
        enabled.setEnabled(true);
        when(config.getConfig()).thenReturn(enabled);
        service = new AgentPreviewService(business, config, previews, jdbc, null, null, null, null, null);
    }

    private Scope scope(String type, int role, Grant... grants) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(JwtInterceptor.ATTR_USERNAME, "operator");
        request.setAttribute(JwtInterceptor.ATTR_USER_TYPE, type);
        return new Scope(request, role, Set.of(grants));
    }

    @Test
    void catalogHasAllMenusAndEnforcesBoundaries() {
        assertEquals(23, catalog.supported().size());
        assertEquals(119, catalog.operations().size());
        Scope staff = scope("STAFF", 2, new Grant("inventory", READ), new Grant("inventory", UPDATE),
                new Grant("datacenter-sites", READ), new Grant("leave-records", DELETE),
                new Grant("projects", CREATE), new Grant("property-funds", UPDATE));
        assertTrue(business.describe(staff, "库存").contains("delta"));
        assertThrows(BusinessException.class, () -> business.query(staff, "inventory.adjust", "{}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "inventory.list", "{}"));
        assertThrows(BusinessException.class, () -> business.query(staff, "datacenter-sites.listSites", "{}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "leave-records.deleteLeave", "{\"id\":1}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "projects.createProject", "{}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "property-funds.transactFund", "{}"));
        assertThrows(BusinessException.class, () -> business.query(staff, "admin.page", "{}"));
        assertThrows(BusinessException.class, () -> business.query(staff, "inventory.list", "{\"size\":101}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "inventory.adjust", "{\"id\":2,\"delta\":0.5}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "inventory.adjust", "{\"id\":2,\"delta\":3,\"username\":\"x\"}"));
        assertThrows(BusinessException.class, () -> business.prepare(staff, "inventory.adjust", "{\"id\":2,\"delta\":1000001}"));
        verifyNoInteractions(inventory);
    }

    @Test
    void validateFormsAndGuardSideEffects() {
        Scope user = scope("ADMIN", 0, new Grant("property-funds", TRANSACT), new Grant("tasks", UPDATE),
                new Grant("todos", CREATE), new Grant("tasks", READ), new Grant("property-categories", UPDATE),
                new Grant("datacenter-servers", CREATE), new Grant("overtime-records", CREATE));
        String payment = "{\"id\":1,\"action\":\"DECREASE\",\"amount\":10.13,\"occurredAt\":\"2026-12-01T09:10:30\"}";
        assertTrue(business.prepare(user, "property-funds.transactFund", payment).parameters().contains("10.13"));
        assertThrows(BusinessException.class, () -> business.prepare(user, "property-funds.transactFund",
                payment.replace("10.13", "0.001")));
        assertThrows(BusinessException.class, () -> business.prepare(user, "tasks.updateTask",
                "{\"id\":1,\"projectId\":2,\"name\":\"test\",\"status\":\"COMPLETED\"}"));
        assertThrows(BusinessException.class, () -> business.prepare(user, "todos.create",
                "{\"title\":\"test\",\"taskId\":23,\"status\":\"completed\"}"));
        assertThrows(BusinessException.class, () -> business.prepare(user, "property-categories.updateCategory",
                "{\"id\":1,\"name\":\"test\",\"status\":\"INACTIVE\"}"));
        assertDoesNotThrow(() -> business.prepare(user, "datacenter-servers.createService",
                "{\"serverId\":1,\"name\":\"test\",\"port\":443}"));
        assertTrue(business.describe(user, "员工管理").contains("createOvertime"));
        assertThrows(BusinessException.class, () -> business.prepare(user, "tasks.updateCurrentProject",
                "{\"projectId\":null}"));
    }

    @Test
    void legacyToolsCheckMenuBeforeAccessingData() {
        var factory = new AgentToolsFactory(business, null, service, null, null, null, null, null, null,
                null, null, null, null, null, null);
        var tools = factory.create(scope("ADMIN", 0, new Grant("inventory", READ)), "test");
        assertTrue(tools.listAssets(null, null, null).contains("权限"));
        assertTrue(tools.previewVisitFormAudit(List.of(1L), "APPROVED").contains("权限"));
        assertTrue(tools.listEmployeePendingApprovals("all", null, null).contains("权限"));
        assertTrue(tools.previewTaskStatusUpdate(List.of(1L), "COMPLETED").contains("权限"));
        verifyNoInteractions(previews);
    }

    @Test
    void queryRedactsIdentifiersAndUsesPagination() {
        Visitor visitor = new Visitor();
        visitor.setId(4L);
        visitor.setName("test");
        visitor.setIdNumber("sensitive");
        visitor.setOpenid("secret");
        when(visitors.findById(4L)).thenReturn(visitor);
        Scope user = scope("ADMIN", 0, new Grant("visitors", READ));
        String result = business.query(user, "visitors.getById", "{\"id\":4}");
        assertTrue(result.contains("test"));
        assertFalse(result.contains("secret"));
        assertFalse(result.contains("sensitive"));
        var one = new BizInventory();
        one.setId(1L);
        var two = new BizInventory();
        two.setId(2L);
        when(inventory.list(null, null)).thenReturn(List.of(one, two));
        var page = JSON.parseObject(business.query(scope("STAFF", 2, new Grant("inventory", READ)),
                "inventory.list", "{\"current\":2,\"size\":1}"));
        assertEquals(2, page.getIntValue("total"));
        assertFalse(page.getBooleanValue("hasMore"));
        assertEquals(2, page.getJSONArray("items").getJSONObject(0).getIntValue("id"));
    }

    @Test
    void roleGrantsAreIntersectedWithVisibleMenusAndEmptyIsNotDefault() {
        SysRoleService roles = mock(SysRoleService.class);
        SysMenuService menus = mock(SysMenuService.class);
        AgentPermissions permissions = new AgentPermissions(jdbc, mock(AgentAccessService.class),
                mock(SysAdminMapper.class), roles, menus, catalog);
        SysMenuTreeDto menu = new SysMenuTreeDto();
        menu.setId(1L);
        menu.setName("事务管理");
        menu.setRouteName("tasks");
        when(roles.getMenuIds(0)).thenReturn(List.of(1L));
        when(menus.getNavigationTree(List.of(1L))).thenReturn(List.of(menu));
        assertTrue(permissions.rows(0).stream().anyMatch(r -> r.granted().contains(STATUS)));
        assertThrows(BusinessException.class, () -> permissions.save(0, Set.of(new Grant("inventory", UPDATE))));
        when(jdbc.queryForList(anyString(), eq(String.class), eq(0))).thenReturn(List.of("[]"));
        assertTrue(permissions.rows(0).stream().allMatch(r -> r.granted().isEmpty()));
        String json = JSON.toJSONString(Set.of(new Grant("tasks", UPDATE), new Grant("inventory", DELETE)));
        when(jdbc.queryForList(anyString(), eq(String.class), eq(0))).thenReturn(List.of(json));
        assertEquals(1, permissions.rows(0).stream().filter(r -> r.granted().contains(UPDATE)).count());
        assertFalse(permissions.rows(0).stream().anyMatch(r -> r.granted().contains(DELETE)));
    }

    @Test
    void previewDoesNotWriteUntilOwnerConfirmsAndCannotBeReplayed() {
        Scope user = scope("STAFF", 2, new Grant("inventory", UPDATE));
        var change = business.prepare(user, "inventory.adjust", "{\"id\":12,\"delta\":-3}");
        doAnswer(inv -> {
            AgentPreview entity = inv.getArgument(0);
            entity.setId(5L);
            when(previews.selectById(5L)).thenReturn(entity);
            return 1;
        }).when(previews).insert(any(AgentPreview.class));
        var preview = service.createBusinessPreview(user, "conversation", change);
        assertTrue(preview.getParameters().contains("-3"));
        assertThrows(BusinessException.class, () -> service.confirm(5L, scope("STAFF", 2), null));
        assertThrows(BusinessException.class, () -> service.confirm(5L, scope("ADMIN", 0, new Grant("inventory", UPDATE)), null));
        verifyNoInteractions(inventory);
        when(jdbc.update(anyString(), eq("PROCESSING"), eq(5L), eq("PENDING"))).thenReturn(0, 1);
        assertThrows(BusinessException.class, () -> service.confirm(5L, user, null));
        verifyNoInteractions(inventory);
        assertTrue(service.confirm(5L, user, null).getResults().getFirst().getSuccess());
        assertThrows(BusinessException.class, () -> service.confirm(5L, user, null));
        verify(inventory, times(1)).adjust(12L, -3, null, "operator");
    }

    @Test
    void springAiExecutesCatalogQueryAndPreviewAgainstLocalModel() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new CopyOnWriteArrayList<String>();
        server.createContext("/", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int turn = requests.size();
            var message = new HashMap<String, Object>();
            message.put("role", "assistant");
            if (turn < 4) {
                String name = List.of("business_catalog", "query_business", "preview_business").get(turn - 1);
                Object arguments = switch (turn) {
                    case 1 -> Map.of("filter", "库存");
                    case 2 -> Map.of("operation", "inventory.list", "parameters", "{}");
                    default -> Map.of("operation", "inventory.adjust", "parameters", "{\"id\":12,\"delta\":-3}");
                };
                message.put("tool_calls", List.of(Map.of("id", "call_" + turn, "type", "function",
                        "function", Map.of("name", name, "arguments", JSON.toJSONString(arguments)))));
            } else {
                message.put("content", "请确认出库");
            }
            var choice = Map.of("index", 0, "message", message, "finish_reason", turn < 4 ? "tool_calls" : "stop");
            byte[] bytes = JSON.toJSONBytes(Map.of("id", "test", "model", "test-model", "created", 1,
                    "object", "chat.completion", "choices", List.of(choice)));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            Scope user = scope("STAFF", 2, new Grant("inventory", READ), new Grant("inventory", UPDATE));
            var item = new BizInventory();
            item.setId(12L);
            item.setSku("SKU-TEST");
            when(inventory.list(null, null)).thenReturn(List.of(item));
            when(previews.insert(any(AgentPreview.class))).thenAnswer(inv -> {
                inv.getArgument(0, AgentPreview.class).setId(61L);
                return 1;
            });
            AgentConfig config = new AgentConfig();
            config.setEnabled(true);
            config.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            config.setApiKey("local-test");
            config.setModel("test-model");
            var configs = mock(AgentConfigService.class);
            when(configs.getConfig()).thenReturn(config);
            var factory = new AgentToolsFactory(business, null, service, null, null, null, null, null, null,
                    null, null, null, null, null, null);
            var chat = new AgentChatService(configs, factory, new AgentAttachmentService());
            var body = new AgentChatRequest();
            body.setMessage("查询库存，给 12 号库存出库 3 件");
            var response = chat.chat(user, body);
            assertEquals(4, requests.size());
            assertTrue(requests.get(1).contains("inventory.adjust"));
            assertTrue(requests.get(2).contains("SKU-TEST"));
            assertTrue(requests.get(3).contains("previewId"));
            assertEquals(61L, response.getPreviews().getFirst().getId());
            verify(inventory).list(null, null);
            verifyNoMoreInteractions(inventory);
        } finally {
            server.stop(0);
        }
    }
}

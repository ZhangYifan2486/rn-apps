package com.example.javacustom.service;

import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.controller.*;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.AgentPermissions.Action;
import com.example.javacustom.service.AgentPermissions.Scope;
import com.example.javacustom.support.ApiResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Method;
import java.util.*;

import static com.example.javacustom.service.AgentPermissions.Action.*;

/**
 * 仅在启动时解析下列白名单。工具参数不能指定 URL、控制器、Java 方法或权限。
 * 原有批量动作继续使用 AgentTools 的专属预览，避免提供第二条执行路径。
 */
@Component
public class AgentBusinessCatalog {
    record Operation(String key, String route, Action action, String title,
                     Object controller, Method method, String verb, String path) {
        boolean allowed(Scope scope) {
            if (!scope.allows(route, action)) return false;
            if (scope.staff() && !JwtInterceptor.isStaffEndpointAllowed(verb, path)) return false;
            if (path.startsWith("/api/datacenter/") && scope.staff() && scope.roleId() != 1) return false;
            if (route.equals("projects") && action != READ && !scope.systemAdmin()) return false;
            if ((path.startsWith("/api/property/") || path.startsWith("/api/projects") || path.startsWith("/api/tasks"))
                    && !scope.staff() && !scope.systemAdmin()) return false;
            if (route.equals("nfc-devices")) {
                if (method.getName().equals("issueToStaff") && (!scope.staff() || scope.roleId() != 3)) return false;
                if (Set.of("myDevices","issueToVisitor","recycle","disable").contains(method.getName())
                        && !scope.staff()) return false;
            }
            return true;
        }
    }

    private final Map<String, Operation> operations = new LinkedHashMap<>();
    private final Map<String, String> labels = new LinkedHashMap<>();
    private final Map<String, Set<Action>> supported = new LinkedHashMap<>();

    public AgentBusinessCatalog(PropertyController property, NfcDeviceController nfc, ProjectTaskController projects,
                                TodoController todos, DatacenterController dc, EmployeeManagementController employee,
                                InventoryController inventory, ProductController products, VisitorController visitors) {
        menu("property-assets", "资产管理", property)
                .read("assetTree", "资产树").read("assetById", "资产详情").read("staffOptions", "资产职员选项")
                .read("assetLogs", "单项资产流水").create("createAsset", "新增资产")
                .update("updateAsset", "修改资产").update("consumeAsset", "消耗资产");
        menu("property-funds", "资金管理", property)
                .read("fundPage", "资金列表").read("fundOptions", "资金选项").read("fundById", "资金详情")
                .read("fundLogs", "单账户流水").read("staffOptions", "资金职员选项")
                .create("createFund", "新增账户").update("updateFund", "修改账户")
                .add(TRANSACT, "transactFund", "资金增减记账").add(ARCHIVE, "archiveFund", "归档账户");
        menu("property-categories", "分类管理", property)
                .read("categories", "分类列表").read("categoryOptions", "分类选项").read("categoryById", "分类详情")
                .create("createCategory", "新增分类").update("updateCategory", "修改分类")
                .delete("deactivateCategory", "停用分类");
        menu("property-logs", "财产流水", property)
                .read("fundLogPage", "资金流水").read("assetLogPage", "资产流水");
        menu("property-reservations", "预定管理", property)
                .read("reservationList", "预定列表").read("reservationById", "预定详情")
                .read("reservationLogs", "预定流水").read("staffOptions", "预定职员选项")
                .create("createReservation", "新增预定").update("updateReservation", "修改预定")
                .update("updateReservationStatus", "变更预定状态").delete("deleteReservation", "删除预定");
        menu("property-subscriptions", "订阅管理", property)
                .read("subscriptionPage", "订阅列表").read("subscriptionSummary", "订阅汇总")
                .read("subscriptionById", "订阅详情").create("createSubscription", "新增订阅")
                .update("updateSubscription", "修改订阅").delete("deleteSubscription", "删除订阅");
        menu("nfc-devices", "NFC 管理", nfc)
                .read("page", "设备列表").read("myDevices", "我的设备").read("getById", "设备详情")
                .create("create", "登记设备").update("update", "更新设备").delete("delete", "删除设备")
                .update("issueToStaff", "发放给职员").update("issueToVisitor", "发放给访客")
                .update("recycle", "回收设备").update("disable", "禁用设备");

        menu("projects", "项目管理", projects).read("projects", "项目列表")
                .create("createProject", "新建项目").delete("deleteProject", "永久删除项目及其全部事务");
        menu("tasks", "事务管理", projects)
                .read("tasks", "项目事务树").read("taskTree", "事务详情树").read("staffOptions", "负责人和参与人选项")
                .read("currentProject", "当前项目").update("updateCurrentProject", "切换全局当前项目")
                .create("createTask", "创建事务").update("updateTask", "编辑事务");
        menu("todos", "待办管理", todos)
                .read("list", "我的待办").read("get", "待办详情").read("categories", "待办分类")
                .read("taskOptions", "可绑定事务").create("create", "新建待办").update("update", "修改待办")
                .update("updateStatus", "修改待办状态").delete("delete", "删除待办");

        menu("datacenter-sites", "场地管理", dc)
                .read("listSites", "场地列表").create("createSite", "新增场地")
                .update("updateSite", "修改场地").delete("deleteSite", "删除场地");
        menu("datacenter-servers", "服务器管理", dc)
                .read("listServers", "服务器、端口及服务监控状态").create("createServer", "新增服务器")
                .update("updateServer", "修改服务器").delete("deleteServer", "删除服务器及其服务")
                .create("createService", "登记服务器服务").update("updateService", "更新服务器服务")
                .delete("deleteService", "删除服务器服务");

        employeeMenu(employee, "attendance", "Attendance", "考勤");
        menu("employee-status", "员工状态", employee).read("statusPage", "按日期查询员工状态");
        employeeMenu(employee, "leave", "Leave", "请假");
        employeeMenu(employee, "overtime", "Overtime", "加班");
        employeeMenu(employee, "trip", "Trip", "出差");
        employeeMenu(employee, "fieldwork", "Fieldwork", "外勤");
        employeeMenu(employee, "reimbursement", "Reimbursement", "报销");

        menu("inventory", "库存管理", inventory)
                .read("list", "库存列表").read("get", "库存详情").read("logs", "出入库流水")
                .create("create", "新增库存").update("update", "修改库存")
                .update("adjust", "调整库存数量").delete("delete", "删除库存");
        menu("products", "商品管理", products)
                .read("list", "商品列表").read("get", "商品详情").create("create", "新增商品")
                .update("update", "修改商品").delete("delete", "删除商品");
        menu("visitors", "访客管理", visitors)
                .read("page", "查询访客").read("getById", "访客详情").update("update", "修改访客资料")
                .delete("clearCar", "清除访客车牌").delete("delete", "删除访客档案");
        // 访客申请单有额外的被访人限制，保留原有工具。
        menu("visit-forms", "申请单管理", null);
    }

    private void employeeMenu(EmployeeManagementController c, String key, String suffix, String title) {
        menu(key + "-records", title + "记录", c)
                .read(key + "Page", "查询" + title).create("create" + suffix, "新增" + title)
                .update("update" + suffix, "修改" + title).delete("delete" + suffix, "删除" + title);
    }

    private Menu menu(String route, String label, Object controller) {
        labels.put(route, label);
        Set<Action> actions = EnumSet.noneOf(Action.class);
        actions.addAll(AgentPermissions.DEFAULTS.getOrDefault(route, Set.of()));
        supported.put(route, actions);
        return new Menu(route, controller);
    }

    private class Menu {
        private final String route;
        private final Object controller;

        Menu(String route, Object controller) {
            this.route = route;
            this.controller = controller;
        }

        Menu read(String method, String title) { return add(READ, method, title); }
        Menu create(String method, String title) { return add(CREATE, method, title); }
        Menu update(String method, String title) { return add(UPDATE, method, title); }
        Menu delete(String method, String title) { return add(DELETE, method, title); }

        Menu add(Action action, String name, String title) {
            Class<?> type = ClassUtils.getUserClass(controller);
            List<Method> methods = Arrays.stream(type.getDeclaredMethods()).filter(m -> m.getName().equals(name)).toList();
            String key = route + "." + name;
            if (methods.size() != 1) throw new IllegalStateException("无法定位 AI 业务接口 " + key);
            Method method = methods.getFirst();
            RequestMapping mapping = org.springframework.core.annotation.AnnotatedElementUtils
                    .findMergedAnnotation(method, RequestMapping.class);
            if (mapping == null || mapping.method().length != 1 || method.isAnnotationPresent(IgnoreToken.class)
                    || type.isAnnotationPresent(IgnoreToken.class) || method.getReturnType() != ApiResponse.class
                    || (action == READ) != (mapping.method()[0] == RequestMethod.GET)
                    || Arrays.stream(method.getParameters()).anyMatch(p -> !p.isNamePresent())) {
                throw new IllegalStateException("AI 业务接口定义无效 " + key);
            }
            String path = type.getAnnotation(RequestMapping.class).value()[0]
                    + (mapping.value().length == 0 ? "" : mapping.value()[0]);
            String verb = mapping.method()[0].name();
            supported.get(route).add(action);
            operations.put(key, new Operation(key, route, action, title, controller, method, verb, path));
            return this;
        }
    }

    Map<String, Set<Action>> supported() { return Collections.unmodifiableMap(supported); }
    String label(String route) { return labels.get(route); }
    String group(String route) {
        if (route.startsWith("property-") || route.equals("nfc-devices")) return "财产管理";
        if (route.startsWith("datacenter-")) return "机房管理";
        if (route.startsWith("visit")) return "访客业务";
        if (route.endsWith("-records") || route.equals("employee-status")) return "员工管理";
        if (route.equals("products") || route.equals("inventory")) return "市场管理";
        return "项目事务管理";
    }
    Collection<Operation> operations() { return operations.values(); }

    Operation require(Scope scope, String key, boolean write) {
        Operation op = operations.get(key);
        if (op == null || write == (op.action() == READ) || !op.allowed(scope)) throw AgentPermissions.denied();
        return op;
    }
}

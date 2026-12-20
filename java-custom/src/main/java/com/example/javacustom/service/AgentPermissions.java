package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.example.javacustom.service.AgentPermissions.Action.*;

/** AI 权限取角色菜单与 AI 授权的交集。业务接口仍负责数据范围、对象归属和业务规则。 */
@Service
@RequiredArgsConstructor
public class AgentPermissions {
    public enum Action { READ, CREATE, UPDATE, DELETE, AUDIT, STATUS, ARCHIVE, TRANSACT }

    public record Grant(String route, Action action) {}
    public record Row(String route, String name, boolean visible, Set<Action> supported, Set<Action> granted) {}
    public record Scope(HttpServletRequest request, Integer roleId, Set<Grant> grants) {
        public String username() { return JwtInterceptor.getLoginUsername(request); }
        public String userType() { return JwtInterceptor.getLoginUserType(request); }
        public boolean staff() { return "STAFF".equals(userType()); }
        public boolean systemAdmin() { return "ADMIN".equals(userType()) && Integer.valueOf(0).equals(roleId); }
        public boolean allows(String route, Action action) {
            return grants.contains(new Grant(route, action));
        }
        public void require(String route, Action action) {
            if (!allows(route, action)) throw denied();
        }
    }

    // 兼容原有工具。新增写入能力必须由系统管理员明确授予。
    static final Map<String, Set<Action>> DEFAULTS = Map.of(
            "property-assets", Set.of(READ, ARCHIVE),
            "projects", Set.of(READ, STATUS), "tasks", Set.of(READ, STATUS),
            "datacenter-servers", Set.of(READ), "datacenter-sites", Set.of(READ),
            "attendance-records", Set.of(READ, AUDIT), "leave-records", Set.of(READ, AUDIT),
            "reimbursement-records", Set.of(READ, AUDIT), "visit-forms", Set.of(READ, AUDIT));

    private final JdbcTemplate jdbc;
    private final AgentAccessService access;
    private final SysAdminMapper admins;
    private final SysRoleService roles;
    private final SysMenuService menus;
    private final AgentBusinessCatalog catalog;

    @PostConstruct
    void initSchema() {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS sys_agent_role_permission (
              role_id INT NOT NULL PRIMARY KEY,
              grants_json TEXT NOT NULL,
              updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """);
    }

    public Scope resolve(HttpServletRequest request) {
        String name = JwtInterceptor.getLoginUsername(request);
        String type = JwtInterceptor.getLoginUserType(request);
        Integer roleId;
        if ("ADMIN".equals(type)) {
            SysAdmin admin = admins.selectOne(new LambdaQueryWrapper<SysAdmin>().eq(SysAdmin::getUsername, name));
            if (admin == null) throw denied();
            roleId = admin.getRole();
        } else if ("STAFF".equals(type)) {
            SysStaff staff = access.findStaff(name);
            if (staff == null || staff.getRole() == null) throw denied();
            try {
                roleId = Integer.valueOf(staff.getRole().trim());
            } catch (NumberFormatException e) {
                throw denied();
            }
        } else throw denied();
        if (roleId == null) throw denied();
        Set<Grant> grants = new HashSet<>();
        for (Row row : rows(roleId)) {
            for (Action a : row.granted()) grants.add(new Grant(row.route(), a));
        }
        return new Scope(request, roleId, Set.copyOf(grants));
    }

    public List<Row> rows(Integer roleId) {
        List<Long> ids = roles.getMenuIds(roleId);
        Map<String, String> visible = new HashMap<>();
        collect(menus.getNavigationTree(ids), new HashSet<>(ids), visible);
        List<String> saved = jdbc.queryForList(
                "SELECT grants_json FROM sys_agent_role_permission WHERE role_id=?", String.class, roleId);
        Set<Grant> grants = saved.isEmpty() ? null : new HashSet<>(JSON.parseArray(saved.getFirst(), Grant.class));
        List<Row> rows = new ArrayList<>();
        catalog.supported().forEach((route, supported) -> {
            Set<Action> allowed = EnumSet.noneOf(Action.class);
            if (visible.containsKey(route)) {
                for (Action action : supported) {
                    boolean enabled = grants == null ? DEFAULTS.getOrDefault(route, Set.of()).contains(action)
                            : grants.contains(new Grant(route, action));
                    if (enabled) allowed.add(action);
                }
            }
            rows.add(new Row(route, visible.getOrDefault(route, catalog.label(route)), visible.containsKey(route),
                    supported, allowed));
        });
        return rows;
    }

    private void collect(List<SysMenuTreeDto> nodes, Set<Long> ids, Map<String, String> visible) {
        for (SysMenuTreeDto node : nodes) {
            if (ids.contains(node.getId())) visible.put(node.getRouteName(), node.getName());
            collect(node.getChildren(), ids, visible);
        }
    }

    public void save(Integer roleId, Set<Grant> grants) {
        Set<Grant> available = new HashSet<>();
        for (Row row : rows(roleId)) {
            if (row.visible()) for (Action a : row.supported()) available.add(new Grant(row.route(), a));
        }
        if (grants == null || !available.containsAll(grants)) throw denied();
        String json = JSON.toJSONString(grants);
        jdbc.update("""
            INSERT INTO sys_agent_role_permission (role_id, grants_json) VALUES (?, ?)
            ON DUPLICATE KEY UPDATE grants_json=?
            """, roleId, json, json);
    }

    static BusinessException denied() {
        return new BusinessException(ApiResponse.CODE_FORBIDDEN, "当前角色未获该菜单或 AI 操作权限，请在角色管理中检查授权");
    }
}

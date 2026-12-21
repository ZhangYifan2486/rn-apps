package com.example.javacustom.interceptor;

import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.annotation.VisitorOnly;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.utils.JwtUtil;
import com.example.javacustom.utils.TokenStore;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 登录拦截器。
 * 流程：判断是否免登录 -> 获取 token -> 解析 token -> 校验 token -> 取出缓存的用户信息。
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    /** 请求属性 key：当前登录用户名 */
    public static Long getVisitorId(HttpServletRequest request) {
        Long visitorId = (Long) request.getAttribute("loginVisitorId");
        if (visitorId == null) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "请先登录访客账号");
        }
        return visitorId;
    }

    public static final String ATTR_USERNAME = "loginUsername";

    /** 请求属性 key：当前登录 token */
    public static final String ATTR_TOKEN = "loginToken";

    /** 请求属性 key：当前登录主体类型（ADMIN / STAFF），旧 token 可能为空 */
    public static final String ATTR_USER_TYPE = "loginUserType";

    private final TokenStore tokenStore;

    private final JwtUtil jwtUtil;

    private final SysAdminMapper adminMapper;

    private final SysStaffMapper staffMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 非控制器方法（静态资源等）直接放行
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        // 跨域预检请求直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        // 标注 @IgnoreToken 的接口（方法或整个 Controller）免登录，直接放行
        if (isIgnoreToken(handlerMethod)) {
            return true;
        }

        // 1. 获取 token（支持 "Bearer xxx" 或直接传 token）
        String token = JwtUtil.extractTokenFromAuthorizationHeader(
                request.getHeader(HttpHeaders.AUTHORIZATION));
        if (!StringUtils.hasText(token)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }

        // 2. 解析 token，校验签名与有效期
        Claims claims;
        try {
            claims = jwtUtil.parseToken(token);
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "登录已过期，请重新登录");
        } catch (Exception e) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "token 非法");
        }

        // 3. 校验 Redis 中是否仍然存在（支持服务端主动失效）
        boolean visitorOnly = handlerMethod.hasMethodAnnotation(VisitorOnly.class);
        boolean visitor = "VISITOR".equals(claims.get(JwtUtil.CLAIM_USER_TYPE, String.class));
        if (visitorOnly != visitor) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "当前身份无权访问此接口");
        }
        if (visitor) {
            String id = tokenStore.getVisitorId(token);
            if (id == null || !id.equals(claims.getSubject())) {
                throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "访客登录已失效，请重新登录");
            }
            request.setAttribute("loginVisitorId", Long.valueOf(id));
            request.setAttribute(ATTR_USER_TYPE, "VISITOR");
            request.setAttribute(ATTR_TOKEN, token);
            return true;
        }

        String username = tokenStore.getUsername(token);
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        String userType = resolveUserType(claims, username);
        if ("STAFF".equals(userType)
                && !isStaffEndpointAllowed(request.getMethod(), request.getServletPath())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "职员账号无权访问此管理接口");
        }
        // 机房管理 / 系统字典接口：职员中仅 leader 角色可用，管理员不受限
        if ("STAFF".equals(userType)
                && (request.getServletPath().startsWith("/api/datacenter")
                || request.getServletPath().startsWith("/api/dict"))
                && !isLeaderStaff(username)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅管理员或 leader 角色可访问机房管理/字典管理接口");
        }

        // 4. 取出用户信息放入请求上下文，供 Controller / 业务逻辑使用
        request.setAttribute(ATTR_USERNAME, username);
        request.setAttribute(ATTR_TOKEN, token);
        request.setAttribute(ATTR_USER_TYPE, userType);
        return true;
    }

    private boolean isLeaderStaff(String username) {
        SysStaff staff = staffMapper.selectOne(
                new LambdaQueryWrapper<SysStaff>().eq(SysStaff::getUsername, username));
        return staff != null && "1".equals(staff.getRole());
    }

    private String resolveUserType(Claims claims, String username) {
        String userType = claims.get(JwtUtil.CLAIM_USER_TYPE, String.class);
        if (userType != null) {
            if (!"ADMIN".equals(userType) && !"STAFF".equals(userType)) {
                throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "登录身份无效");
            }
            return userType;
        }

        long adminCount = adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username));
        long staffCount = staffMapper.selectCount(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username));
        if ((adminCount > 0) == (staffCount > 0)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "登录身份不明确，请重新登录");
        }
        return staffCount > 0 ? "STAFF" : "ADMIN";
    }

    public static boolean isStaffEndpointAllowed(String method, String path) {
        // 内置 AI 助手：对话与预览确认对职员开放，配置接口在 Controller 内部校验系统管理员权限
        if (path.equals("/api/agent") || path.startsWith("/api/agent/")) {
            return true;
        }
        if (path.equals("/api/projects") || path.startsWith("/api/projects/")
                || path.startsWith("/api/tasks/") || path.equals("/api/tasks")) {
            return true;
        }
        // 待办管理：管理员与职员均可访问，数据按创建人隔离（Service 内部校验归属，仅创建人可见）
        if (path.equals("/api/todos") || path.startsWith("/api/todos/")) {
            return true;
        }
        // 站内消息：职员可拉取/已读自己的消息；发送与已发送历史由 Service 校验仅管理员可用
        if (path.equals("/api/messages") || path.startsWith("/api/messages/")) {
            return true;
        }
        // 员工聊天：职员可查看会话列表、发起聊天、收发消息（仅限会话参与者，Service 内部校验）
        if (path.equals("/api/chat") || path.startsWith("/api/chat/")) {
            return true;
        }
        if (("POST".equals(method) && (path.equals("/api/staff/logout") || path.equals("/api/staff/password")))
                || ("GET".equals(method)
                && (path.equals("/api/staff/me") || path.equals("/api/staff/navigation")))
                || ("PUT".equals(method) && path.equals("/api/staff/me/car"))) {
            return true;
        }
        if (path.equals("/api/nfc-device") || path.startsWith("/api/nfc-device/")) {
            return true;
        }
        // 访客业务（访客管理、访客申请单）：放行给职员（含 employee 角色）
        if (path.equals("/api/visitor") || path.startsWith("/api/visitor/")
                || path.equals("/api/visit-form") || path.startsWith("/api/visit-form/")) {
            return true;
        }
        // 财产管理：放行给职员（含 employee 角色）
        if (path.equals("/api/property") || path.startsWith("/api/property/")) {
            return true;
        }
        // 市场管理（商品管理、库存管理）：放行给职员（含 employee 角色）
        if (path.equals("/api/products") || path.startsWith("/api/products/")
                || path.equals("/api/inventory") || path.startsWith("/api/inventory/")) {
            return true;
        }
        // 员工管理域：职员可查询自己名下数据、提交记录，并可参与审批
        if ("GET".equals(method) && path.startsWith("/api/employee/")) {
            return true;
        }
        if ("POST".equals(method)
                && (path.matches("/api/employee/(attendance|leaves|overtimes|trips|fieldworks|reimbursements)")
                || path.equals("/api/employee/attendance/punch")
                || path.matches("/api/employee/(attendance|leaves|reimbursements)/\\d+/audit"))) {
            return true;
        }
        // 机房管理：职员放行，由 preHandle 进一步校验仅 leader 角色可用
        if (path.equals("/api/datacenter") || path.startsWith("/api/datacenter/")) {
            return true;
        }
        // 系统字典：职员放行，由 preHandle 进一步校验仅 leader 角色可用
        if (path.equals("/api/dict") || path.startsWith("/api/dict/")) {
            return true;
        }
        return false;
    }

    /**
     * 判断当前请求的接口是否标注了 {@link IgnoreToken}（方法或所在 Controller 类上）。
     *
     * @param handlerMethod 当前处理请求的方法
     * @return true 表示免登录
     */
    private boolean isIgnoreToken(HandlerMethod handlerMethod) {
        return AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), IgnoreToken.class)
                || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), IgnoreToken.class);
    }

    /**
     * 从请求上下文中获取当前登录用户名。
     *
     * @param request 当前请求
     * @return 用户名，未登录时返回 null
     */
    public static String getLoginUsername(HttpServletRequest request) {
        return (String) request.getAttribute(ATTR_USERNAME);
    }

    /**
     * 从请求上下文中获取当前登录 token。
     *
     * @param request 当前请求
     * @return token，未登录时返回 null
     */
    public static String getLoginToken(HttpServletRequest request) {
        return (String) request.getAttribute(ATTR_TOKEN);
    }

    public static String getLoginUserType(HttpServletRequest request) {
        return (String) request.getAttribute(ATTR_USER_TYPE);
    }
}

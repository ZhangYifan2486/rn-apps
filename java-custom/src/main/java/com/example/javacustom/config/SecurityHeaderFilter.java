package com.example.javacustom.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 统一安全响应头过滤器。
 * <p>
 * 防御常见的浏览器侧风险：
 * <ul>
 *     <li>X-Content-Type-Options：禁止浏览器猜测响应类型；</li>
 *     <li>X-Frame-Options：禁止被 iframe 嵌套（点击劫持）；</li>
 *     <li>Referrer-Policy：避免把带 token 的地址泄漏给第三方站点；</li>
 *     <li>接口响应不缓存，防止敏感数据被本地缓存。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class SecurityHeaderFilter extends OncePerRequestFilter {

    /** 接口路径前缀 */
    private static final String API_PREFIX = "/api/";

    private final SecurityProperties securityProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        SecurityProperties.Headers headers = securityProperties.getHeaders();
        if (headers.isEnabled()) {
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("X-Frame-Options", headers.getFrameOptions());
            response.setHeader("Referrer-Policy", headers.getReferrerPolicy());
            // 现代浏览器已废弃该头，显式置 0 关闭旧的反射型 XSS 过滤器
            response.setHeader("X-XSS-Protection", "0");
            if (request.getRequestURI() != null && request.getRequestURI().startsWith(API_PREFIX)) {
                response.setHeader("Cache-Control", "no-store");
                response.setHeader("Pragma", "no-cache");
            }
        }
        filterChain.doFilter(request, response);
    }
}

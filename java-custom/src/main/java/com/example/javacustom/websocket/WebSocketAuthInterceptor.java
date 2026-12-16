package com.example.javacustom.websocket;

import com.example.javacustom.utils.JwtUtil;
import com.example.javacustom.utils.TokenStore;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * WebSocket 握手鉴权：与 HTTP 接口保持同一套 JWT + Redis Token 校验规则。
 * <p>
 * token 优先从查询参数 {@code ?token=xxx} 获取（RN / 浏览器 WebSocket 均方便携带），
 * 也兼容 {@code Authorization: Bearer xxx} 请求头。校验失败返回 401，拒绝升级。
 * </p>
 */
@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    private final JwtUtil jwtUtil;

    private final TokenStore tokenStore;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        String token = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams()
                .getFirst("token");
        if (!StringUtils.hasText(token)) {
            token = JwtUtil.extractTokenFromAuthorizationHeader(
                    request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        }
        if (!StringUtils.hasText(token)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            // 1. 校验签名与有效期
            Claims claims = jwtUtil.parseToken(token);
            // 2. 校验 Redis 中的登录态（支持服务端主动失效）
            String username = tokenStore.getUsername(token);
            if (!StringUtils.hasText(username)) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            String userType = claims.get(JwtUtil.CLAIM_USER_TYPE, String.class);
            attributes.put(MessageWebSocketHandler.ATTR_USERNAME, username);
            attributes.put(MessageWebSocketHandler.ATTR_USER_TYPE,
                    userType == null ? "" : userType);
            return true;
        } catch (Exception e) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
        // 无需额外处理
    }
}

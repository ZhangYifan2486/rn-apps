package com.example.javacustom.websocket;

import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 消息推送 WebSocket 处理器。
 * <p>
 * 连接地址：{@code ws://host:8080/ws/messages?token=<登录token>}
 * 同一账号允许多个设备同时在线，消息按用户名推送到该用户的所有会话。
 * </p>
 * <p>推送事件（JSON）：</p>
 * <ul>
 *     <li>{@code {"type":"connected","username":"xxx"}} 连接成功</li>
 *     <li>{@code {"type":"pong"}} 心跳响应（客户端可发 {@code ping} 或 {@code {"type":"ping"}}）</li>
 *     <li>{@code {"type":"chat_message","conversationId":1,"message":{...ChatMessageVo}}}
 *         新聊天消息；接收方 {@code message.mine=false}，发送方其他设备 {@code mine=true}</li>
 *     <li>{@code {"type":"system_message","message":{...MessagePullVo}}} 新系统通知</li>
 * </ul>
 */
@Slf4j
@Component
public class MessageWebSocketHandler extends TextWebSocketHandler {

    /** 握手阶段写入的属性 key：登录用户名 */
    public static final String ATTR_USERNAME = "wsUsername";

    /** 握手阶段写入的属性 key：登录主体类型（STAFF / ADMIN） */
    public static final String ATTR_USER_TYPE = "wsUserType";

    private static final int SEND_TIME_LIMIT_MILLIS = 5000;

    private static final int BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;

    /** 用户名 -> (sessionId -> 并发安全的会话) */
    private final Map<String, Map<String, WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();

    /** sessionId -> 并发安全的会话 */
    private final Map<String, WebSocketSession> sessionsById = new ConcurrentHashMap<>();

    /** sessionId -> 用户名 */
    private final Map<String, String> userBySessionId = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String username = resolveUsername(session);
        if (!StringUtils.hasText(username)) {
            session.close(new CloseStatus(1008, "未登录"));
            return;
        }
        String key = username.trim();
        WebSocketSession decorated = new ConcurrentWebSocketSessionDecorator(
                session, SEND_TIME_LIMIT_MILLIS, BUFFER_SIZE_LIMIT_BYTES);
        sessionsById.put(session.getId(), decorated);
        userBySessionId.put(session.getId(), key);
        sessionsByUser.computeIfAbsent(key, k -> new ConcurrentHashMap<>())
                .put(session.getId(), decorated);
        log.info("[WebSocket] 用户 {} 已连接，当前在线会话数：{}", key, sessionsByUser.size());
        sendJson(decorated, Map.of("type", "connected", "username", key));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        if (!StringUtils.hasText(payload)) {
            return;
        }
        String trimmed = payload.trim();
        boolean ping = "ping".equalsIgnoreCase(trimmed)
                || trimmed.replace(" ", "").equalsIgnoreCase("{\"type\":\"ping\"}");
        if (ping) {
            WebSocketSession current = sessionsById.get(session.getId());
            if (current != null) {
                sendJson(current, Map.of("type", "pong"));
            }
        }
        // 客户端其他上行消息暂不需要处理，业务写操作仍走 HTTP 接口
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanup(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("[WebSocket] 连接异常 {}：{}", session.getId(), exception.getMessage());
        cleanup(session);
    }

    /**
     * 向指定用户名的所有在线设备推送事件；用户不在线时直接忽略。
     */
    public void sendToUser(String username, Object payload) {
        if (!StringUtils.hasText(username) || payload == null) {
            return;
        }
        Map<String, WebSocketSession> targets = sessionsByUser.get(username.trim());
        if (targets == null || targets.isEmpty()) {
            return;
        }
        String text = JSON.toJSONString(payload);
        for (WebSocketSession target : targets.values()) {
            sendText(target, text);
        }
    }

    /**
     * 指定用户当前是否有在线连接（调试/排查用）。
     */
    public boolean isOnline(String username) {
        if (!StringUtils.hasText(username)) {
            return false;
        }
        Map<String, WebSocketSession> sessions = sessionsByUser.get(username.trim());
        return sessions != null && !sessions.isEmpty();
    }

    private void cleanup(WebSocketSession session) {
        String sessionId = session.getId();
        sessionsById.remove(sessionId);
        String username = userBySessionId.remove(sessionId);
        if (username == null) {
            return;
        }
        Map<String, WebSocketSession> sessions = sessionsByUser.get(username);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                sessionsByUser.remove(username, sessions);
            }
        }
        log.info("[WebSocket] 用户 {} 断开连接 {}", username, sessionId);
    }

    private String resolveUsername(WebSocketSession session) {
        Object value = session.getAttributes().get(ATTR_USERNAME);
        return value == null ? null : String.valueOf(value);
    }

    private void sendJson(WebSocketSession session, Object payload) {
        sendText(session, JSON.toJSONString(payload));
    }

    private void sendText(WebSocketSession session, String text) {
        if (session == null) {
            return;
        }
        try {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(text));
            }
        } catch (Exception e) {
            log.warn("[WebSocket] 推送失败 {}：{}", session.getId(), e.getMessage());
            cleanup(session);
            try {
                session.close();
            } catch (Exception ignored) {
                // 忽略关闭异常
            }
        }
    }
}

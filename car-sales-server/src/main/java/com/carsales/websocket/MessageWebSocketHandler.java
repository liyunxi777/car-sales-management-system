package com.carsales.websocket;

import com.carsales.common.context.LoginUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 站内消息 WebSocket 处理器（CLAUDE.md 2.7.1，FR-11.1 ~ FR-11.8）。
 *
 * <p>职责：连接建立/关闭时维护「接收人员工ID → 会话集合」映射；处理心跳（ping → pong）；
 * 提供 {@link #sendToUser} 给推送服务按员工 ID 广播（同一员工多连接均推送，FR-11.2）。</p>
 *
 * <p>消息 JSON 由 {@link MessagePushService} 组装，本类只负责投递。</p>
 */
@Slf4j
@Component
public class MessageWebSocketHandler extends TextWebSocketHandler {

    /** 握手阶段写入 session attributes 的登录用户键 */
    public static final String ATTR_LOGIN_USER = "loginUser";

    /** 接收人员工ID → 会话集合（ConcurrentHashMap 保证并发安全） */
    private final Map<Long, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = resolveUserId(session);
        if (userId == null) {
            try {
                session.close(CloseStatus.POLICY_VIOLATION);
            } catch (Exception ignore) {
                // 关闭异常无需处理
            }
            return;
        }
        sessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
        log.info("WebSocket 连接建立：userId={}, sessionId={}, 当前连接数={}",
                userId, session.getId(), sessions.get(userId).size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 心跳：客户端发 ping，服务端回 pong（FR-11.8）
        String payload = message.getPayload();
        if ("ping".equals(payload)) {
            session.sendMessage(new TextMessage("pong"));
        }
        // 其余帧忽略（业务消息只由服务端单向推送，客户端不通过 WebSocket 上报）
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = resolveUserId(session);
        if (userId == null) {
            return;
        }
        Set<WebSocketSession> set = sessions.get(userId);
        if (set != null) {
            set.remove(session);
            if (set.isEmpty()) {
                sessions.remove(userId);
            }
        }
        log.info("WebSocket 连接关闭：userId={}, sessionId={}, status={}",
                userId, session.getId(), status.getCode());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        // 传输异常：关闭会话，交由 afterConnectionClosed 清理，避免连接泄漏（FR-11.8）
        log.warn("WebSocket 传输异常：sessionId={}, msg={}", session.getId(), exception.getMessage());
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (Exception ignore) {
            // 忽略
        }
    }

    /**
     * 向指定员工的所有在线会话推送消息（FR-11.2）。
     *
     * <p>WebSocketSession 非线程安全，sendMessage 加锁；单连接失败隔离，不影响其他连接。</p>
     */
    public void sendToUser(Long userId, String json) {
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) {
            return;
        }
        for (WebSocketSession session : set) {
            if (!session.isOpen()) {
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(new TextMessage(json));
                }
            } catch (Exception e) {
                log.warn("消息发送失败（已隔离）：userId={}, sessionId={}", userId, session.getId(), e);
            }
        }
    }

    /** 从 session attributes 取登录用户 ID */
    private Long resolveUserId(WebSocketSession session) {
        Object value = session.getAttributes().get(ATTR_LOGIN_USER);
        if (value instanceof LoginUser) {
            return ((LoginUser) value).getId();
        }
        return null;
    }
}

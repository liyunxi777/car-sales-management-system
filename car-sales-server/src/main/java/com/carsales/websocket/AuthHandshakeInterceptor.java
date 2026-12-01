package com.carsales.websocket;

import com.carsales.common.context.LoginUser;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.util.JwtUtil;
import com.carsales.entity.Employee;
import com.carsales.service.EmployeeService;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * WebSocket 握手鉴权拦截器（FR-11.1）。
 *
 * <p>握手阶段校验 JWT（前端经 URL 查询参数 {@code ?token=xxx} 携带，与 HTTP 拦截器同一套
 * 校验逻辑）：token 合法 + 员工在职 + token_version 一致才放行，否则拒绝握手。
 * 校验通过后把 {@link LoginUser} 写入 attributes 供 {@link MessageWebSocketHandler} 读取。</p>
 */
@Slf4j
@Component
public class AuthHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtUtil jwtUtil;
    private final EmployeeService employeeService;

    public AuthHandshakeInterceptor(JwtUtil jwtUtil, EmployeeService employeeService) {
        this.jwtUtil = jwtUtil;
        this.employeeService = employeeService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = extractToken(request);
        if (token == null) {
            log.warn("WebSocket 握手被拒：缺少 token");
            return false;
        }
        Claims claims = jwtUtil.parse(token);
        if (claims == null) {
            log.warn("WebSocket 握手被拒：token 无效或已过期");
            return false;
        }
        Long employeeId;
        try {
            employeeId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return false;
        }
        Employee employee = employeeService.getByIdIgnoreStatus(employeeId);
        if (employee == null) {
            return false;
        }
        if (employee.getStatus() != null && employee.getStatus() == EmployeeStatus.DISABLED) {
            return false;
        }
        Integer tokenVersion = claims.get("ver", Integer.class);
        if (employee.getTokenVersion() != null && !employee.getTokenVersion().equals(tokenVersion)) {
            return false;
        }

        attributes.put(MessageWebSocketHandler.ATTR_LOGIN_USER, new LoginUser(
                employee.getId(), employee.getName(), employee.getAccount(), employee.getRole()));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 无后续处理
    }

    /** 从 URL 查询参数提取 token */
    private String extractToken(ServerHttpRequest request) {
        URI uri = request.getURI();
        String query = uri.getQuery();
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && "token".equals(kv[0])) {
                try {
                    return URLDecoder.decode(kv[1], StandardCharsets.UTF_8.name());
                } catch (Exception e) {
                    return kv[1];
                }
            }
        }
        return null;
    }
}

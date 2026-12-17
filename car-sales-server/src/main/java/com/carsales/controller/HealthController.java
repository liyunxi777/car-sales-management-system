package com.carsales.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 探针端点：{@code GET /health}（存活）与 {@code GET /ready}（就绪）。
 *
 * <p>刻意使用 {@code @Controller} 而非 {@code @RestController}：后者会被
 * {@code WebConfigurer} 的全局前缀规则挂到 {@code /api} 下，而探针需要暴露在根路径
 * 供负载均衡 / 容器编排直接访问；拦截器只覆盖 {@code /api/**}，根路径探针天然无需登录。</p>
 *
 * <p>响应只返回 UP/DOWN，不回传版本号、连接串、数据量等内部信息。</p>
 */
@Slf4j
@Controller
public class HealthController {

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** 存活探针：进程能处理请求即返回 UP，不依赖数据库等外部资源 */
    @GetMapping("/health")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        return ResponseEntity.ok(body);
    }

    /** 就绪探针：校验数据库连接可用；不可用时返回 503，供流量摘除 */
    @GetMapping("/ready")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> ready() {
        boolean dbUp = databaseAvailable();
        Map<String, Object> checks = new LinkedHashMap<>();
        checks.put("db", dbUp ? "UP" : "DOWN");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", dbUp ? "UP" : "DOWN");
        body.put("checks", checks);
        return dbUp
                ? ResponseEntity.ok(body)
                : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    private boolean databaseAvailable() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (Exception e) {
            log.warn("就绪检查失败：数据库连接不可用", e);
            return false;
        }
    }
}

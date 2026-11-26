package com.carsales.common.util;

import com.carsales.common.enums.Role;
import com.carsales.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具：签发与解析。
 *
 * <p>token 载荷：{@code sub} = 员工 ID，{@code role} = 角色编码，
 * {@code ver} = 员工 token_version（改密/停用后旧 token 立即失效）。</p>
 */
@Slf4j
@Component
public class JwtUtil {

    private final AppProperties appProperties;
    private final SecretKey secretKey;

    public JwtUtil(AppProperties appProperties) {
        this.appProperties = appProperties;
        byte[] keyBytes = appProperties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret 长度不足 32 字节，无法用于 HS256 签名");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 签发 token。
     *
     * @param employeeId  员工 ID
     * @param role        角色
     * @param tokenVersion 员工 token 版本号
     */
    public String generateToken(Long employeeId, Role role, Integer tokenVersion) {
        long now = System.currentTimeMillis();
        long expireMillis = appProperties.getJwt().getExpireSeconds() * 1000L;
        return Jwts.builder()
                .setSubject(String.valueOf(employeeId))
                .claim("role", role == null ? null : role.getCode())
                .claim("ver", tokenVersion == null ? 0 : tokenVersion)
                .setIssuer(appProperties.getJwt().getIssuer())
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + expireMillis))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析 token，失败返回 null（由调用方决定 401 的提示文案）。
     */
    public Claims parse(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(secretKey)
                    .requireIssuer(appProperties.getJwt().getIssuer())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            log.debug("token 已过期：{}", e.getMessage());
            return null;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("token 解析失败：{}", e.getMessage());
            return null;
        }
    }

    /** 从请求头值中剥离 Bearer 前缀 */
    public String resolveToken(String headerValue) {
        String prefix = appProperties.getJwt().getTokenPrefix();
        if (headerValue == null || headerValue.isBlank()) {
            return null;
        }
        if (prefix != null && !prefix.isBlank() && headerValue.startsWith(prefix)) {
            return headerValue.substring(prefix.length()).trim();
        }
        return headerValue.trim();
    }

    public String getHeaderName() {
        return appProperties.getJwt().getHeaderName();
    }
}
package com.carsales.common.util;

import com.carsales.config.AppProperties;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 密码工具：BCrypt 加密与校验。
 *
 * <p>仅使用 spring-security-crypto 的 BCrypt 实现，不引入 Spring Security 过滤器链
 * （CLAUDE.md 1.2）。禁止明文、禁止 MD5（CLAUDE.md 2.6）。</p>
 */
@Component
public class PasswordUtil {

    private final BCryptPasswordEncoder encoder;

    public PasswordUtil(AppProperties appProperties) {
        // BCrypt 强度固定为 10，与 sql/init.sql 中 admin 的哈希一致
        this.encoder = new BCryptPasswordEncoder(10);
    }

    /** 生成 BCrypt 哈希 */
    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /** 校验明文与哈希是否匹配 */
    public boolean matches(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null || encodedPassword.isBlank()) {
            return false;
        }
        return encoder.matches(rawPassword, encodedPassword);
    }
}
package com.carsales.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用自定义配置项，对应 application.yml 中的 {@code app.*}。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** JWT 配置 */
    private Jwt jwt = new Jwt();

    /** 上传配置 */
    private Upload upload = new Upload();

    /** 跨域配置 */
    private Cors cors = new Cors();

    /** 登录安全策略 */
    private Security security = new Security();

    @Getter
    @Setter
    public static class Jwt {
        /** 签名密钥，生产环境必须通过环境变量覆盖，长度 ≥ 32 字节 */
        private String secret = "car-sales-default-secret-key-please-change-in-prod";

        /** token 有效期（秒），默认 8 小时 */
        private long expireSeconds = 28800L;

        /** token 请求头名称 */
        private String headerName = "Authorization";

        /** token 前缀 */
        private String tokenPrefix = "Bearer ";

        /** 签发者 */
        private String issuer = "car-sales";
    }

    @Getter
    @Setter
    public static class Upload {
        /** 上传根目录（图片、合同附件、导出文件） */
        private String path = "./upload";

        /** 图片单张大小上限（字节），默认 2MB */
        private long imageMaxSize = 2 * 1024 * 1024L;

        /** 图片允许的扩展名白名单 */
        private List<String> imageAllowExtensions = new ArrayList<>(List.of("jpg", "jpeg", "png"));

        /** 合同附件单份大小上限（字节），默认 10MB */
        private long contractMaxSize = 10 * 1024 * 1024L;

        /** 合同附件允许的扩展名白名单 */
        private List<String> contractAllowExtensions =
                new ArrayList<>(List.of("jpg", "jpeg", "png", "pdf", "doc", "docx"));
    }

    @Getter
    @Setter
    public static class Cors {
        /** 允许的前端来源 */
        private List<String> allowedOrigins =
                new ArrayList<>(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
    }

    @Getter
    @Setter
    public static class Security {
        /** 连续登录失败多少次后锁定账号（FR-1.3：5 次） */
        private int maxLoginFailCount = 5;

        /** 锁定时长（分钟，FR-1.3：10 分钟） */
        private int lockMinutes = 10;

        /** 初始密码（新建员工与重置密码时使用） */
        private String initialPassword = "Car@123456";
    }
}
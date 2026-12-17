package com.carsales.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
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

    /** 库存预警策略 */
    private Stock stock = new Stock();

    /** 导出文件保留策略 */
    private Export export = new Export();

    @Getter
    @Setter
    public static class Jwt {
        /** 签名密钥，生产环境必须通过环境变量覆盖，长度 ≥ 32 字节 */
        private String secret = "car-sales-default-secret-key-please-change-in-prod";

        /**
         * token 有效期（秒），默认 30 分钟（CLAUDE.md 2.6）。
         *
         * <p>配合 {@code POST /api/auth/refresh} 实现 FR-1.4「30 分钟<b>无操作</b>自动退出」：
         * 前端在活动时节流续签，无操作超过有效期则 token 自然过期、被拦截器判 401。
         * 不要为了省事把此值调大，那会让「无操作超时」失效。</p>
         */
        private long expireSeconds = 1800L;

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

    @Getter
    @Setter
    public static class Stock {
        /**
         * 车型未配置库存预警下限时的系统默认值（FR-4.3 / FR-9.7）。
         * 在库数低于此值触发「低于下限」预警。
         */
        private int defaultAlertMin = 2;

        /**
         * 车型未配置库存预警上限时的系统默认值。
         * 在库数高于此值提示积压。
         */
        private int defaultAlertMax = 20;
    }

    @Getter
    @Setter
    public static class Export {
        /**
         * 导出文件保留天数（FR-10.9「导出文件保留期限到期自动清理」）。
         * 超过该天数的历史导出文件由定时任务从磁盘删除，任务记录保留用于审计。
         */
        private int retentionDays = 7;
    }

    /**
     * 启动期集中校验配置项，避免错误配置在运行期才暴露（如 JWT 密钥过短、阈值倒挂）。
     *
     * <p>校验失败直接抛异常阻止启动：这些配置一旦错误，登录或库存预警会静默失效，
     * 排查成本远高于启动失败。</p>
     */
    @PostConstruct
    public void validate() {
        if (jwt.secret == null || jwt.secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret 长度不足 32 字节，无法用于 HS256 签名，请通过 APP_JWT_SECRET 覆盖");
        }
        if (jwt.expireSeconds <= 0) {
            throw new IllegalStateException("app.jwt.expire-seconds 必须为正数，当前：" + jwt.expireSeconds);
        }
        if (security.maxLoginFailCount <= 0 || security.lockMinutes <= 0) {
            throw new IllegalStateException("app.security 的失败次数与锁定时长必须为正数");
        }
        if (!StringUtils.hasText(security.initialPassword)) {
            throw new IllegalStateException("app.security.initial-password 不能为空");
        }
        if (stock.defaultAlertMin < 0 || stock.defaultAlertMax <= 0) {
            throw new IllegalStateException("app.stock 默认预警阈值不能为负，且上限须大于 0");
        }
        if (stock.defaultAlertMin > stock.defaultAlertMax) {
            throw new IllegalStateException(String.format(
                    "app.stock 默认预警下限(%d)不得大于上限(%d)，否则所有车型恒触发预警",
                    stock.defaultAlertMin, stock.defaultAlertMax));
        }
        if (cors.allowedOrigins == null || cors.allowedOrigins.isEmpty()) {
            throw new IllegalStateException("app.cors.allowed-origins 不能为空，否则前端跨域请求全部失败");
        }
        if (export.retentionDays <= 0) {
            throw new IllegalStateException("app.export.retention-days 必须为正数，否则导出文件刚生成就会被清理");
        }
    }
}
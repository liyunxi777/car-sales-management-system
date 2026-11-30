package com.carsales.config;

import com.carsales.annotation.RequireRole;
import com.carsales.interceptor.AuthInterceptor;
import com.carsales.interceptor.RoleInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


/**
 * 拦截器与路径前缀配置。
 *
 * <ul>
 *   <li>{@link AuthInterceptor}：解析 token、写入 {@link com.carsales.common.context.UserContext}，
 *       校验登录态与 token 版本号；</li>
 *   <li>{@link RoleInterceptor}：读取处理类上的 {@link RequireRole} 做角色鉴权；</li>
 *   <li>统一 API 前缀 {@code /api}（CLAUDE.md 2.3），Controller 无需重复书写。</li>
 * </ul>
 */
@Configuration
public class WebConfigurer implements WebMvcConfigurer {

    /** 全局 API 前缀 */
    public static final String API_PREFIX = "/api";

    private final AuthInterceptor authInterceptor;
    private final RoleInterceptor roleInterceptor;

    public WebConfigurer(AuthInterceptor authInterceptor, RoleInterceptor roleInterceptor) {
        this.authInterceptor = authInterceptor;
        this.roleInterceptor = roleInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 登录拦截：仅排除「确实无需登录态」的精确路径。
        //
        // 1) 不要把 /api/auth/** 整段排除：change-password、current-user、logout、refresh
        //    都需要 UserContext 提供「当前是谁」，整段放行会导致这些接口拿不到登录人，
        //    只能各自重复解析 token（详见 docs/api/01-认证登录-接口契约.md「免登录白名单」）。
        // 2) /api/dicts/** 也**不再**免登录：需求 3.3 要求所有接口校验登录态，
        //    且登录页只有账号+密码两个输入框、不需要任何下拉字典，匿名读取没有功能需求。
        registry.addInterceptor(authInterceptor)
                .addPathPatterns(API_PREFIX + "/**")
                .excludePathPatterns(
                        API_PREFIX + "/auth/login",
                        "/error"
                )
                .order(1);

        // 角色拦截：只对带 @RequireRole 的接口生效
        registry.addInterceptor(roleInterceptor)
                .addPathPatterns(API_PREFIX + "/**")
                .order(2);
    }

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(API_PREFIX, c -> c.isAnnotationPresent(
                org.springframework.web.bind.annotation.RestController.class));
    }

    // 字符编码过滤器由 Spring Boot 的 HttpEncodingAutoConfiguration 自动注册
    // （spring.http.encoding，默认 UTF-8 + force），此处不再重复声明，避免 bean 名冲突。
}
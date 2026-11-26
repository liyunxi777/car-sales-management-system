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
        // 登录拦截：排除登录接口、静态资源与错误页
        registry.addInterceptor(authInterceptor)
                .addPathPatterns(API_PREFIX + "/**")
                .excludePathPatterns(
                        API_PREFIX + "/auth/**",
                        API_PREFIX + "/dicts/**",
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
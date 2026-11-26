package com.carsales.annotation;

import com.carsales.common.enums.Role;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色权限声明，由 {@code RoleInterceptor} 统一校验。
 *
 * <p>用法：</p>
 * <pre>{@code
 * @RequireRole(Role.ADMIN)
 * @PostMapping("/employees")
 * public Result<Long> create(@Validated @RequestBody EmployeeCreateForm form) { ... }
 * }</pre>
 *
 * <p>注意：本注解只管「角色」，数据归属（如销售只能操作本人订单）
 * 必须在 Service 层显式校验（CLAUDE.md 2.6）。</p>
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色，满足任意一个即通过 */
    Role[] value();
}
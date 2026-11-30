package com.carsales.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注接口在「强制修改密码」期间仍可访问（需求 FR-1.3 / FR-9.1）。
 *
 * <p>员工 {@code must_change_pwd=1}（首次登录或密码被管理员重置）时，
 * {@code AuthInterceptor} 会拦截其全部请求并返回业务码
 * {@link com.carsales.common.results.ResultCode#PASSWORD_NEED_CHANGE}，
 * 仅本注解标注的接口例外——否则用户会被锁死，连改密接口都调不到。</p>
 *
 * <p>当前仅 {@code POST /api/auth/change-password} 需要标注。</p>
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowMustChangePwd {
}

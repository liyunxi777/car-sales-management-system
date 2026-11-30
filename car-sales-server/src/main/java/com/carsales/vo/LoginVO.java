package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 登录成功出参（FR-1.1）。
 *
 * <p>{@code tokenExpireSeconds} 一并返回，前端据此安排续签节流
 * （见 docs/api/01-认证登录-接口契约.md 第 4 条 refresh），
 * 避免前端把有效期硬编码而与后端配置漂移。</p>
 */
@Getter
@Setter
public class LoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** JWT，前端存 localStorage，后续请求带 Authorization 头 */
    private String token;

    /** token 有效期（秒） */
    private Long tokenExpireSeconds;

    /** 登录人信息 */
    private EmployeeVO employee;
}

package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 登录入参（FR-1.1）。
 *
 * <p>密码以明文提交（依赖 HTTPS 传输保护），后端用 BCrypt 与库中密文比对，
 * 禁止明文或 MD5 存储（CLAUDE.md 2.6）。</p>
 */
@Getter
@Setter
public class LoginForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 登录账号 */
    @NotBlank(message = "请输入账号")
    @Size(max = 32, message = "账号长度不能超过 32 个字符")
    private String account;

    /** 明文密码 */
    @NotBlank(message = "请输入密码")
    @Size(max = 64, message = "密码长度不能超过 64 个字符")
    private String password;
}

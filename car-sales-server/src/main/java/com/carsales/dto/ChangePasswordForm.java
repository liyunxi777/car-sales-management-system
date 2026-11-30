package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 修改本人密码入参（FR-1.5 / FR-8.2）。
 *
 * <p>必须验证原密码（CLAUDE.md 2.6）。</p>
 *
 * <p><b>密码复杂度待需求确认</b>：需求文档未定义密码规则，当前只做「长度 ≥ 8」兜底，
 * 与前端 {@code utils/validate.js} 保持一致。后端明确规则后须同步修改本类、
 * {@code PasswordUtil} 校验与前端校验规则（见 docs/api/01-认证登录-接口契约.md 第五节）。</p>
 */
@Getter
@Setter
public class ChangePasswordForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 密码最小长度，与前端 utils/validate.js 的 PASSWORD_MIN_LENGTH 一致 */
    public static final int MIN_LENGTH = 8;

    /** 原密码 */
    @NotBlank(message = "请输入原密码")
    private String oldPassword;

    /** 新密码 */
    @NotBlank(message = "请输入新密码")
    @Size(min = MIN_LENGTH, message = "新密码长度不能少于 8 位")
    private String newPassword;
}

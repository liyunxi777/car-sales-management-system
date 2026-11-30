package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 重置密码出参（`POST /api/employees/{id}/reset-password`）。
 *
 * <p>只含初始密码明文，不含员工信息：调用方本来就在员工列表页，
 * 已有该员工的全部展示数据，无需重复下发。</p>
 *
 * <p>该接口同时递增 {@code token_version}，被重置者的旧 token 立即失效，
 * 必须用新密码重新登录（CLAUDE.md 2.6）。</p>
 */
@Getter
@Setter
public class ResetPasswordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 初始密码明文，仅本次响应返回一次 */
    private String initialPassword;
}

package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 续签 token 出参（FR-1.4 无操作超时的滑动会话）。
 *
 * <p>结构与 {@link LoginVO} 的 token 部分一致，但不返回员工信息：
 * 续签只换令牌，前端已有的用户信息无需重新下发。</p>
 */
@Getter
@Setter
public class TokenVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 新签发的 JWT */
    private String token;

    /** 新有效期（秒） */
    private Long tokenExpireSeconds;
}

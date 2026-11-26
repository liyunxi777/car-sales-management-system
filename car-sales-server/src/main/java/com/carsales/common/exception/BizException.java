package com.carsales.common.exception;

import com.carsales.common.results.ResultCode;

/**
 * 业务异常：业务规则或状态前置条件不满足时抛出。
 *
 * <p>由全局异常处理器统一转换为 HTTP 200 + 业务错误码（见 CLAUDE.md 2.3），
 * 前端据 {@code code} 统一提示 {@code msg}。</p>
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ResultCode resultCode;

    public BizException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.resultCode = resultCode;
    }

    public BizException(ResultCode resultCode, Object... args) {
        super(String.format(resultCode.getMsg(), args));
        this.resultCode = resultCode;
    }

    /** 自定义提示信息（错误码仍沿用 resultCode） */
    public BizException(ResultCode resultCode, String msg) {
        super(msg);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }

    public int getCode() {
        return resultCode.getCode();
    }
}
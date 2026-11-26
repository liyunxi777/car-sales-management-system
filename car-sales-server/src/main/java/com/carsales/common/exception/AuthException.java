package com.carsales.common.exception;

import com.carsales.common.results.ResultCode;

/**
 * 未登录 / 登录态失效：拦截器与登录接口抛出，全局处理器转换为 HTTP 401。
 */
public class AuthException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ResultCode resultCode;

    public AuthException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.resultCode = resultCode;
    }

    public AuthException(ResultCode resultCode, String msg) {
        super(msg);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }
}
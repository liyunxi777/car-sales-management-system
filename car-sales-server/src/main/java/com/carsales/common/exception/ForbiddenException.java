package com.carsales.common.exception;

import com.carsales.common.results.ResultCode;

/**
 * 权限不足：角色不符或数据归属不符时抛出，全局处理器转换为 HTTP 403。
 */
public class ForbiddenException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ResultCode resultCode;

    public ForbiddenException() {
        this(ResultCode.FORBIDDEN);
    }

    public ForbiddenException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.resultCode = resultCode;
    }

    public ForbiddenException(ResultCode resultCode, String msg) {
        super(msg);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }
}
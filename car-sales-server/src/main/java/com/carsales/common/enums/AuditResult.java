package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 审核结果（字典 AuditResult，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum AuditResult implements IntegerCodeEnum {

    /** 通过 */
    PASS(1, "通过"),
    /** 驳回 */
    REJECT(2, "驳回");

    @EnumValue
    private final Integer code;
    private final String desc;

    AuditResult(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static AuditResult of(Integer code) {
        return AbstractCodeEnum.of(AuditResult.class, code);
    }

    public static AuditResult ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(AuditResult.class, code);
    }
}

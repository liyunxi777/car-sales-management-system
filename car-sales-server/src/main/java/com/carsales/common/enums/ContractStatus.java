package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 合同状态（字典 ContractStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum ContractStatus implements IntegerCodeEnum {

    /** 待签 */
    UNSIGNED(1, "待签"),
    /** 已签 */
    SIGNED(2, "已签"),
    /** 已作废 */
    VOID(3, "已作废");

    @EnumValue
    private final Integer code;
    private final String desc;

    ContractStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static ContractStatus of(Integer code) {
        return AbstractCodeEnum.of(ContractStatus.class, code);
    }

    public static ContractStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(ContractStatus.class, code);
    }
}

package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 客户状态（字典 CustomerStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum CustomerStatus implements IntegerCodeEnum {

    /** 跟进中 */
    FOLLOWING(1, "跟进中"),
    /** 已成交 */
    DEALT(2, "已成交"),
    /** 已流失 */
    LOST(3, "已流失");

    @EnumValue
    private final Integer code;
    private final String desc;

    CustomerStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static CustomerStatus of(Integer code) {
        return AbstractCodeEnum.of(CustomerStatus.class, code);
    }

    public static CustomerStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(CustomerStatus.class, code);
    }
}

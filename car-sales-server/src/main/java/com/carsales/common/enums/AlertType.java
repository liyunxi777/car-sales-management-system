package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 库存预警类型（字典 AlertType，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum AlertType implements IntegerCodeEnum {

    /** 低于下限 */
    BELOW_MIN(1, "低于下限"),
    /** 高于上限 */
    ABOVE_MAX(2, "高于上限");

    @EnumValue
    private final Integer code;
    private final String desc;

    AlertType(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static AlertType of(Integer code) {
        return AbstractCodeEnum.of(AlertType.class, code);
    }

    public static AlertType ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(AlertType.class, code);
    }
}

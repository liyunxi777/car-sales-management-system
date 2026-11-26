package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 变速箱类型（字典 GearboxType，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum GearboxType implements IntegerCodeEnum {

    /** 手动 */
    MANUAL(1, "手动"),
    /** 自动 */
    AUTOMATIC(2, "自动");

    @EnumValue
    private final Integer code;
    private final String desc;

    GearboxType(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static GearboxType of(Integer code) {
        return AbstractCodeEnum.of(GearboxType.class, code);
    }

    public static GearboxType ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(GearboxType.class, code);
    }
}

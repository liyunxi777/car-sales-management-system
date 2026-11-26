package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 燃油类型（字典 FuelType，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum FuelType implements IntegerCodeEnum {

    /** 汽油 */
    GASOLINE(1, "汽油"),
    /** 柴油 */
    DIESEL(2, "柴油"),
    /** 混动 */
    HYBRID(3, "混动"),
    /** 纯电 */
    ELECTRIC(4, "纯电");

    @EnumValue
    private final Integer code;
    private final String desc;

    FuelType(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static FuelType of(Integer code) {
        return AbstractCodeEnum.of(FuelType.class, code);
    }

    public static FuelType ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(FuelType.class, code);
    }
}

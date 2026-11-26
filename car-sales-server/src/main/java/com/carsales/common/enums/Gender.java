package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 性别（字典 Gender，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum Gender implements IntegerCodeEnum {

    /** 男 */
    MALE(1, "男"),
    /** 女 */
    FEMALE(2, "女"),
    /** 未知 */
    UNKNOWN(0, "未知");

    @EnumValue
    private final Integer code;
    private final String desc;

    Gender(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static Gender of(Integer code) {
        return AbstractCodeEnum.of(Gender.class, code);
    }

    public static Gender ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(Gender.class, code);
    }
}

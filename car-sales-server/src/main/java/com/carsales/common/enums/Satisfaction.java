package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 满意度（字典 Satisfaction，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum Satisfaction implements IntegerCodeEnum {

    /** 非常满意 */
    VERY_SATISFIED(1, "非常满意"),
    /** 满意 */
    SATISFIED(2, "满意"),
    /** 一般 */
    NORMAL(3, "一般"),
    /** 不满意 */
    DISSATISFIED(4, "不满意");

    @EnumValue
    private final Integer code;
    private final String desc;

    Satisfaction(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static Satisfaction of(Integer code) {
        return AbstractCodeEnum.of(Satisfaction.class, code);
    }

    public static Satisfaction ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(Satisfaction.class, code);
    }
}

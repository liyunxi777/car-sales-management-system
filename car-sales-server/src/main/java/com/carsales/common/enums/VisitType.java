package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 回访类型（字典 VisitType，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum VisitType implements IntegerCodeEnum {

    /** 售后回访 */
    AFTER_SALE(1, "售后回访"),
    /** 投诉回访 */
    COMPLAINT(2, "投诉回访"),
    /** 首保提醒 */
    FIRST_MAINTAIN(3, "首保提醒"),
    /** 其他 */
    OTHER(4, "其他");

    @EnumValue
    private final Integer code;
    private final String desc;

    VisitType(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static VisitType of(Integer code) {
        return AbstractCodeEnum.of(VisitType.class, code);
    }

    public static VisitType ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(VisitType.class, code);
    }
}

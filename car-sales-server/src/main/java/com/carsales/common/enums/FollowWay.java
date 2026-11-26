package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 跟进方式（字典 FollowWay，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum FollowWay implements IntegerCodeEnum {

    /** 电话 */
    PHONE(1, "电话"),
    /** 微信 */
    WECHAT(2, "微信"),
    /** 到店 */
    VISIT(3, "到店"),
    /** 试驾 */
    TEST_DRIVE(4, "试驾"),
    /** 其他 */
    OTHER(5, "其他");

    @EnumValue
    private final Integer code;
    private final String desc;

    FollowWay(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static FollowWay of(Integer code) {
        return AbstractCodeEnum.of(FollowWay.class, code);
    }

    public static FollowWay ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(FollowWay.class, code);
    }
}

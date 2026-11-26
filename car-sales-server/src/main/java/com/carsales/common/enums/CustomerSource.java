package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 客户来源（字典 CustomerSource，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum CustomerSource implements IntegerCodeEnum {

    /** 门店进店 */
    STORE(1, "门店进店"),
    /** 电话咨询 */
    PHONE(2, "电话咨询"),
    /** 网络平台 */
    ONLINE(3, "网络平台"),
    /** 老客户转介绍 */
    REFERRAL(4, "老客户转介绍"),
    /** 车展/其他 */
    OTHER(5, "车展/其他");

    @EnumValue
    private final Integer code;
    private final String desc;

    CustomerSource(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static CustomerSource of(Integer code) {
        return AbstractCodeEnum.of(CustomerSource.class, code);
    }

    public static CustomerSource ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(CustomerSource.class, code);
    }
}

package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 车辆库存状态（字典 VehicleStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum VehicleStatus implements IntegerCodeEnum {

    /** 在库 */
    IN_STOCK(1, "在库"),
    /** 已预定 */
    RESERVED(2, "已预定"),
    /** 已售 */
    SOLD(3, "已售"),
    /** 停售-异常 */
    STOPPED(4, "停售-异常");

    @EnumValue
    private final Integer code;
    private final String desc;

    VehicleStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static VehicleStatus of(Integer code) {
        return AbstractCodeEnum.of(VehicleStatus.class, code);
    }

    public static VehicleStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(VehicleStatus.class, code);
    }
}

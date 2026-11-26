package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 启用状态（字典 EnableStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum EnableStatus implements IntegerCodeEnum {

    /** 启用 */
    ENABLED(1, "启用"),
    /** 停用 */
    DISABLED(0, "停用");

    @EnumValue
    private final Integer code;
    private final String desc;

    EnableStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static EnableStatus of(Integer code) {
        return AbstractCodeEnum.of(EnableStatus.class, code);
    }

    public static EnableStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(EnableStatus.class, code);
    }
}

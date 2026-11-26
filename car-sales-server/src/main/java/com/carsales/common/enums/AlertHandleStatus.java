package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 库存预警处理状态（字典 AlertHandleStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum AlertHandleStatus implements IntegerCodeEnum {

    /** 未处理 */
    UNHANDLED(1, "未处理"),
    /** 已处理 */
    HANDLED(2, "已处理");

    @EnumValue
    private final Integer code;
    private final String desc;

    AlertHandleStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static AlertHandleStatus of(Integer code) {
        return AbstractCodeEnum.of(AlertHandleStatus.class, code);
    }

    public static AlertHandleStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(AlertHandleStatus.class, code);
    }
}

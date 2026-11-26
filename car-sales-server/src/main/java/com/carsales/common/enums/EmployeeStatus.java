package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 员工状态（字典 EmployeeStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum EmployeeStatus implements IntegerCodeEnum {

    /** 在职 */
    ON_JOB(1, "在职"),
    /** 停用 */
    DISABLED(0, "停用");

    @EnumValue
    private final Integer code;
    private final String desc;

    EmployeeStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static EmployeeStatus of(Integer code) {
        return AbstractCodeEnum.of(EmployeeStatus.class, code);
    }

    public static EmployeeStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(EmployeeStatus.class, code);
    }
}

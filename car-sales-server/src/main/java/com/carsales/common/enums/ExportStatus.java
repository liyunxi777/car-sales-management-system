package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 导出任务状态（字典 ExportStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum ExportStatus implements IntegerCodeEnum {

    /** 处理中 */
    PROCESSING(1, "处理中"),
    /** 成功 */
    SUCCESS(2, "成功"),
    /** 失败 */
    FAILED(3, "失败");

    @EnumValue
    private final Integer code;
    private final String desc;

    ExportStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static ExportStatus of(Integer code) {
        return AbstractCodeEnum.of(ExportStatus.class, code);
    }

    public static ExportStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(ExportStatus.class, code);
    }
}

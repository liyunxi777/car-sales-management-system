package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 回访任务状态（字典 VisitTaskStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum VisitTaskStatus implements IntegerCodeEnum {

    /** 待回访 */
    PENDING(1, "待回访"),
    /** 已回访待关闭 */
    VISITED(2, "已回访待关闭"),
    /** 已关闭 */
    CLOSED(3, "已关闭");

    @EnumValue
    private final Integer code;
    private final String desc;

    VisitTaskStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static VisitTaskStatus of(Integer code) {
        return AbstractCodeEnum.of(VisitTaskStatus.class, code);
    }

    public static VisitTaskStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(VisitTaskStatus.class, code);
    }
}

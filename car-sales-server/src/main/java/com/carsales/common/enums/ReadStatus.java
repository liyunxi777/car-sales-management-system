package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 消息读取状态（字典 ReadStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum ReadStatus implements IntegerCodeEnum {

    /** 已读 */
    READ(1, "已读"),
    /** 未读 */
    UNREAD(0, "未读");

    @EnumValue
    private final Integer code;
    private final String desc;

    ReadStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static ReadStatus of(Integer code) {
        return AbstractCodeEnum.of(ReadStatus.class, code);
    }

    public static ReadStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(ReadStatus.class, code);
    }
}

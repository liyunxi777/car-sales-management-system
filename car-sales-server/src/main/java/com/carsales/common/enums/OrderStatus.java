package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 销售订单状态（字典 OrderStatus，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum OrderStatus implements IntegerCodeEnum {

    /** 草稿 */
    DRAFT(1, "草稿"),
    /** 待审核 */
    PENDING_AUDIT(2, "待审核"),
    /** 已审核 */
    AUDITED(3, "已审核"),
    /** 已完成 */
    COMPLETED(4, "已完成"),
    /** 已驳回 */
    REJECTED(5, "已驳回"),
    /** 已取消 */
    CANCELED(6, "已取消");

    @EnumValue
    private final Integer code;
    private final String desc;

    OrderStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static OrderStatus of(Integer code) {
        return AbstractCodeEnum.of(OrderStatus.class, code);
    }

    public static OrderStatus ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(OrderStatus.class, code);
    }
}

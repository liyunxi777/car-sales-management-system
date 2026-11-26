package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 订单流转动作（字典 OrderAction，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum OrderAction implements IntegerCodeEnum {

    /** 创建 */
    CREATE(1, "创建"),
    /** 提交 */
    SUBMIT(2, "提交"),
    /** 审核通过 */
    AUDIT_PASS(3, "审核通过"),
    /** 驳回 */
    REJECT(4, "驳回"),
    /** 撤回 */
    WITHDRAW(5, "撤回"),
    /** 收款确认 */
    PAYMENT_CONFIRM(6, "收款确认"),
    /** 取消 */
    CANCEL(7, "取消"),
    /** 交车登记 */
    DELIVER(8, "交车登记"),
    /** 修改 */
    UPDATE(9, "修改");

    @EnumValue
    private final Integer code;
    private final String desc;

    OrderAction(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static OrderAction of(Integer code) {
        return AbstractCodeEnum.of(OrderAction.class, code);
    }

    public static OrderAction ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(OrderAction.class, code);
    }
}

package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 库存变动原因（字典 StockChangeReason，见 sql/dict.sql / 需求文档 6.4.1）。
 */
@Getter
public enum StockChangeReason implements IntegerCodeEnum {

    /** 入库 */
    INBOUND(1, "入库"),
    /** 订单提交 */
    ORDER_SUBMIT(2, "订单提交"),
    /** 撤回 */
    WITHDRAW(3, "撤回"),
    /** 驳回 */
    REJECT(4, "驳回"),
    /** 取消 */
    CANCEL(5, "取消"),
    /** 收款完成 */
    PAYMENT_DONE(6, "收款完成"),
    /** 手工停售 */
    MANUAL_STOP(7, "手工停售"),
    /** 手工恢复 */
    MANUAL_RESUME(8, "手工恢复");

    @EnumValue
    private final Integer code;
    private final String desc;

    StockChangeReason(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static StockChangeReason of(Integer code) {
        return AbstractCodeEnum.of(StockChangeReason.class, code);
    }

    public static StockChangeReason ofNullable(Integer code) {
        return AbstractCodeEnum.ofNullable(StockChangeReason.class, code);
    }
}

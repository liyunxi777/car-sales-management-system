package com.carsales.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * 站内消息事件类型，对应 t_message.event_type VARCHAR(32) 与字典 EventType。
 *
 * <p>每个事件类型决定：触发时机、接收人、关联业务类型与跳转目标
 * （见需求文档 6.5 / 6.5.1）。</p>
 */
@Getter
public enum EventType {

    ORDER_PENDING_AUDIT("订单待审核", BizType.SALES_ORDER),
    ORDER_AUDITED("订单审核通过", BizType.SALES_ORDER),
    ORDER_REJECTED("订单被驳回", BizType.SALES_ORDER),
    ORDER_CANCELED("订单已取消", BizType.SALES_ORDER),
    PAYMENT_CONFIRMED("收款已确认", BizType.SALES_ORDER),
    DELIVERY_REGISTERED("交车已登记", BizType.SALES_ORDER),
    REVISIT_TASK_CREATED("回访任务已创建", BizType.REVISIT_TASK),
    FOLLOW_UP_DUE("跟进提醒", BizType.CUSTOMER),
    STOCK_ALERT("库存预警", BizType.VEHICLE_MODEL);

    /** 前端展示用标题（默认值，可由业务侧覆盖） */
    private final String title;

    /** 该事件默认关联的业务类型 */
    private final BizType bizType;

    EventType(String title, BizType bizType) {
        this.title = title;
        this.bizType = bizType;
    }

    public String getCode() {
        return name();
    }

    public static EventType of(String code) {
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未知的消息事件类型：" + code));
    }

    public static EventType ofNullable(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElse(null);
    }
}
package com.carsales.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * 消息关联业务类型，对应 t_message.biz_type 与字典 BizType（需求文档 6.5.1）。
 *
 * <p>{@code route} 为前端跳转的相对路径模板，{@code {id}} 由 bizId 替换。</p>
 */
@Getter
public enum BizType {

    SALES_ORDER("销售订单", "/orders/{id}"),
    CUSTOMER("客户", "/customers/{id}"),
    VEHICLE_MODEL("车型", "/vehicle-models/{id}"),
    CONTRACT("合同", "/contracts/{id}"),
    REVISIT_TASK("回访任务", "/revisit-tasks/{id}");

    private final String desc;
    private final String route;

    BizType(String desc, String route) {
        this.desc = desc;
        this.route = route;
    }

    public String getCode() {
        return name();
    }

    /** 生成跳转路径 */
    public String routeOf(Long bizId) {
        return route.replace("{id}", bizId == null ? "" : String.valueOf(bizId));
    }

    public static BizType of(String code) {
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未知的业务类型：" + code));
    }

    public static BizType ofNullable(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElse(null);
    }
}
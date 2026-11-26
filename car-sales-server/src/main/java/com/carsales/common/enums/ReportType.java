package com.carsales.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * 导出报表类型，对应 t_export_task.report_type 与字典 ReportType（需求文档 6.5.2）。
 */
@Getter
public enum ReportType {

    SALES_SUMMARY("销售汇总"),
    BRAND_SALES("品牌销量"),
    MODEL_SALES("车型销量"),
    SALES_BY_STAFF("销售顾问业绩"),
    CUSTOMER_SUMMARY("客户统计"),
    STOCK_SUMMARY("库存统计");

    private final String desc;

    ReportType(String desc) {
        this.desc = desc;
    }

    public String getCode() {
        return name();
    }

    public static ReportType of(String code) {
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未知的报表类型：" + code));
    }

    public static ReportType ofNullable(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(e -> e.name().equals(code))
                .findFirst()
                .orElse(null);
    }
}
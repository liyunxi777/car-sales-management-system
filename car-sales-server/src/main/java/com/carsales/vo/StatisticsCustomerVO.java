package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 客户与回访统计 VO（FR-10.6 ~ FR-10.8）。
 */
@Getter
@Setter
public class StatisticsCustomerVO {

    /** 客户总量 */
    private Long totalCount;

    /** 新增客户数（时间范围内） */
    private Long newCount;

    /** 成交客户数（状态=已成交，用于计算转化率） */
    private Long dealtCount;

    /** 成交转化率（成交客户 / 总客户，百分比字符串，如 "25.00"） */
    private String conversionRate;

    /** 意向等级分布（name=等级中文名，value=数量） */
    private List<NameValueVO> byIntent;

    /** 客户来源分布（name=来源中文名，value=数量） */
    private List<NameValueVO> bySource;

    /** 按销售顾问（name=销售姓名，value=客户数，amount=成交量） */
    private List<NameValueVO> byStaff;

    /** 回访总次数（时间范围内） */
    private Long revisitCount;

    /** 满意度分布（name=满意度中文名，value=数量） */
    private List<NameValueVO> bySatisfaction;
}

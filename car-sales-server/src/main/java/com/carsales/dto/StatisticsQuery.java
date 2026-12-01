package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 统计查询入参（销售/客户统计时间范围）。
 */
@Getter
@Setter
public class StatisticsQuery {

    /** 开始日期（yyyy-MM-dd，含） */
    private String startDate;

    /** 结束日期（yyyy-MM-dd，含） */
    private String endDate;
}

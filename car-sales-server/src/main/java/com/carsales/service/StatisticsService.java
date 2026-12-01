package com.carsales.service;

import com.carsales.dto.StatisticsQuery;
import com.carsales.vo.StatisticsCustomerVO;
import com.carsales.vo.StatisticsSalesVO;
import com.carsales.vo.StatisticsStockVO;

/**
 * 数据统计服务（FR-10.1 ~ FR-10.8）。契约见 docs/api/10-数据统计-接口契约.md。
 */
public interface StatisticsService {

    /** 车辆销售统计（汇总 + 趋势 + 品牌/车型/销售维度） */
    StatisticsSalesVO salesSummary(StatisticsQuery query);

    /** 库存统计（在库数、库存总值、预警、按车型） */
    StatisticsStockVO stockSummary();

    /** 客户与回访统计（总量/新增/转化率 + 意向/来源/销售维度 + 回访满意度） */
    StatisticsCustomerVO customerSummary(StatisticsQuery query);
}

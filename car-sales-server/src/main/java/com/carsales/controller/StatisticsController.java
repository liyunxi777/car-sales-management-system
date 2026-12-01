package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.Result;
import com.carsales.dto.StatisticsQuery;
import com.carsales.service.StatisticsService;
import com.carsales.vo.StatisticsCustomerVO;
import com.carsales.vo.StatisticsSalesVO;
import com.carsales.vo.StatisticsStockVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 数据统计接口（需求 5.10，FR-10.1 ~ FR-10.8）。
 *
 * <p>契约：{@code docs/api/10-数据统计-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/statistics.js}。</p>
 *
 * <p>权限（需求 3.2）：销售统计 ADMIN/FINANCE；库存统计 ADMIN/STOCK；客户统计仅 ADMIN。
 * SALES 不开放统计面板。</p>
 */
@Validated
@RestController
@RequestMapping("/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    /** 车辆销售统计（FR-10.1 ~ FR-10.4） */
    @GetMapping("/sales")
    @RequireRole({Role.ADMIN, Role.FINANCE})
    public Result<StatisticsSalesVO> sales(@Valid StatisticsQuery query) {
        return Result.success(statisticsService.salesSummary(query));
    }

    /** 库存统计（FR-10.5） */
    @GetMapping("/stock")
    @RequireRole({Role.ADMIN, Role.STOCK})
    public Result<StatisticsStockVO> stock() {
        return Result.success(statisticsService.stockSummary());
    }

    /** 客户与回访统计（FR-10.6 ~ FR-10.8） */
    @GetMapping("/customer")
    @RequireRole({Role.ADMIN})
    public Result<StatisticsCustomerVO> customer(@Valid StatisticsQuery query) {
        return Result.success(statisticsService.customerSummary(query));
    }
}

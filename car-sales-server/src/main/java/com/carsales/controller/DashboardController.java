package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.Result;
import com.carsales.service.DashboardService;
import com.carsales.vo.DashboardWorkbenchVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页工作台接口（契约 {@code docs/api/13-首页工作台-接口契约.md}）。
 *
 * <p>四角色均可访问；返回字段按角色裁剪，未展示字段为 {@code null}。</p>
 */
@Validated
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** 工作台聚合指标 */
    @GetMapping("/workbench")
    @RequireRole({Role.ADMIN, Role.SALES, Role.STOCK, Role.FINANCE})
    public Result<DashboardWorkbenchVO> workbench() {
        return Result.success(dashboardService.getWorkbench());
    }
}

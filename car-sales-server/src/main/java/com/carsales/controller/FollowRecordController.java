package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.FollowRecordQuery;
import com.carsales.service.CustomerService;
import com.carsales.vo.FollowRecordVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 跟进记录独立查询接口（需求 3.2 矩阵 / FR-3.5）。
 *
 * <p>客户详情内的跟进时间线走 {@code GET /customers/{id}/follow-ups}（见 CustomerController）；
 * 本控制器提供跨客户的跟进记录总览分页列表（「跟进记录」菜单页）。</p>
 *
 * <p>契约：{@code docs/api/06-客户管理-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/customer.js}。</p>
 */
@Validated
@RestController
@RequestMapping("/follow-ups")
public class FollowRecordController {

    private final CustomerService customerService;

    public FollowRecordController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /** 分页查询跟进记录（ADMIN/FINANCE 全部，SALES 本人；STOCK 无权限） */
    @GetMapping
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<PageResult<FollowRecordVO>> page(@Valid FollowRecordQuery query) {
        return Result.success(customerService.pageFollowUps(query));
    }
}

package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.StockAlertHandleForm;
import com.carsales.dto.StockAlertQuery;
import com.carsales.service.StockAlertService;
import com.carsales.vo.StockAlertVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 库存预警接口（需求 5.4，FR-4.3 / FR-4.4）。
 *
 * <p>接口契约：{@code docs/api/05-车辆档案与库存-接口契约.md} §四.7~8。</p>
 *
 * <p>权限：查询对全部登录角色开放；标记已处理仅 ADMIN、STOCK。</p>
 */
@Validated
@RestController
@RequestMapping("/stock-alerts")
public class StockAlertController {

    private final StockAlertService stockAlertService;

    public StockAlertController(StockAlertService stockAlertService) {
        this.stockAlertService = stockAlertService;
    }

    /** 预警分页列表 */
    @GetMapping
    public Result<PageResult<StockAlertVO>> page(@Valid StockAlertQuery query) {
        return Result.success(stockAlertService.pageQuery(query));
    }

    /** 标记已处理 */
    @RequireRole({Role.ADMIN, Role.STOCK})
    @PatchMapping("/{id}/handle")
    public Result<StockAlertVO> handle(@PathVariable Long id,
                                       @Valid @RequestBody(required = false) StockAlertHandleForm form) {
        StockAlertHandleForm safeForm = form == null ? new StockAlertHandleForm() : form;
        return Result.success("处理成功", stockAlertService.handle(id, safeForm));
    }
}

package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.VehicleForm;
import com.carsales.dto.VehicleQuery;
import com.carsales.service.VehicleService;
import com.carsales.vo.StockSummaryVO;
import com.carsales.vo.VehicleVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 车辆档案接口（需求 5.2 / 5.4，FR-2.x / FR-4.x）。
 *
 * <p>接口契约：{@code docs/api/05-车辆档案与库存-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/vehicle.js}。</p>
 *
 * <p>权限：查询对全部登录角色开放；新增/编辑仅 ADMIN、STOCK；删除仅 ADMIN。
 * 故 {@code @RequireRole} 加在写操作方法上。</p>
 */
@Validated
@RestController
@RequestMapping("/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    /** 车辆分页列表（品牌/车型/颜色/状态/VIN 关键字筛选） */
    @GetMapping
    public Result<PageResult<VehicleVO>> page(@Valid VehicleQuery query) {
        return Result.success(vehicleService.pageQuery(query));
    }

    /** 各车型在库数量汇总（FR-4.2） */
    @GetMapping("/stock-summary")
    public Result<List<StockSummaryVO>> stockSummary() {
        return Result.success(vehicleService.stockSummary());
    }

    /** 车辆详情 */
    @GetMapping("/{id}")
    public Result<VehicleVO> detail(@PathVariable Long id) {
        return Result.success(vehicleService.getDetail(id));
    }

    /** 新增入库（FR-4.1：录入即入库，状态「在库」） */
    @RequireRole({Role.ADMIN, Role.STOCK})
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<VehicleVO> create(@Valid @RequestBody VehicleForm form) {
        return Result.success("入库成功", vehicleService.create(form));
    }

    /** 编辑（VIN 不可改，FR-2.6） */
    @RequireRole({Role.ADMIN, Role.STOCK})
    @PutMapping("/{id}")
    public Result<VehicleVO> update(@PathVariable Long id, @Valid @RequestBody VehicleForm form) {
        return Result.success("修改成功", vehicleService.update(id, form));
    }

    /** 删除（仅 ADMIN；已售不可删，FR-2.6） */
    @RequireRole(Role.ADMIN)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        vehicleService.delete(id);
        return Result.success("删除成功", null);
    }
}

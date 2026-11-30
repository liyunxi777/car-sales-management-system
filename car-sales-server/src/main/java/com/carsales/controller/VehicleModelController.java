package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.StatusPatchForm;
import com.carsales.dto.VehicleModelForm;
import com.carsales.dto.VehicleModelQuery;
import com.carsales.service.VehicleModelService;
import com.carsales.vo.ModelOptionVO;
import com.carsales.vo.VehicleModelVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 车型管理接口（需求 5.9，FR-9.5 / FR-9.6 / FR-9.7）。
 *
 * <p>接口契约：{@code docs/api/04-品牌车型分类-接口契约.md} §五；
 * 前端封装：{@code car-sales-web/src/api/brandModel.js}。</p>
 *
 * <p>权限同品牌：查询对全部登录角色开放，写操作仅 ADMIN，故 {@code @RequireRole}
 * 加在方法上而非类上。</p>
 *
 * <p>路径用 {@code /vehicle-models} 而非 {@code /models}：REST 资源名用复数名词
 * （CLAUDE.md 2.2），且 {@code model} 在本系统语境下易与数据模型混淆。</p>
 */
@Validated
@RestController
@RequestMapping("/vehicle-models")
public class VehicleModelController {

    private final VehicleModelService vehicleModelService;

    public VehicleModelController(VehicleModelService vehicleModelService) {
        this.vehicleModelService = vehicleModelService;
    }

    /** 车型分页列表（品牌、名称、状态筛选） */
    @GetMapping
    public Result<PageResult<VehicleModelVO>> page(@Valid VehicleModelQuery query) {
        return Result.success(vehicleModelService.pageQuery(query));
    }

    /**
     * 车型下拉选项：仅启用，可按品牌过滤。
     * 车辆录入时先选品牌再选车型（FR-2.7）。
     */
    @GetMapping("/options")
    public Result<List<ModelOptionVO>> options(
            @RequestParam(required = false) Long brandId) {
        return Result.success(vehicleModelService.listOptions(brandId));
    }

    /** 车型详情（含品牌名、生效阈值、车辆引用标记） */
    @GetMapping("/{id}")
    public Result<VehicleModelVO> detail(@PathVariable Long id) {
        return Result.success(vehicleModelService.getDetail(id));
    }

    /** 新增车型 */
    @RequireRole(Role.ADMIN)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<VehicleModelVO> create(@Valid @RequestBody VehicleModelForm form) {
        return Result.success("新增成功", vehicleModelService.create(form));
    }

    /**
     * 修改车型资料（名称/价格/阈值/备注；状态走 PATCH）。
     * 所属品牌在未被车辆引用时可改，已引用则返回 3015。
     */
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}")
    public Result<VehicleModelVO> update(@PathVariable Long id,
                                         @Valid @RequestBody VehicleModelForm form) {
        return Result.success("修改成功", vehicleModelService.updateProfile(id, form));
    }

    /** 启用/停用车型（被车辆引用后只能停用，FR-9.6） */
    @RequireRole(Role.ADMIN)
    @PatchMapping("/{id}")
    public Result<VehicleModelVO> patchStatus(@PathVariable Long id,
                                              @Valid @RequestBody StatusPatchForm form) {
        return Result.success("修改成功", vehicleModelService.patchStatus(id, form));
    }

    /** 删除车型（逻辑删除；被车辆引用时拒绝，FR-9.6） */
    @RequireRole(Role.ADMIN)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        vehicleModelService.delete(id);
        return Result.success("删除成功", null);
    }
}

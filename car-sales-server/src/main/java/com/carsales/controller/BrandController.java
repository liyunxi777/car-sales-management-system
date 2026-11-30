package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.BrandForm;
import com.carsales.dto.BrandQuery;
import com.carsales.dto.StatusPatchForm;
import com.carsales.service.BrandService;
import com.carsales.vo.BrandOptionVO;
import com.carsales.vo.BrandVO;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 品牌管理接口（需求 5.9，FR-9.4 / FR-9.6）。
 *
 * <p>接口契约：{@code docs/api/04-品牌车型分类-接口契约.md} §四；
 * 前端封装：{@code car-sales-web/src/api/brandModel.js}。</p>
 *
 * <p>权限（需求 3.2）：查询对全部登录角色开放（车辆录入、客户意向车型都要读品牌下拉，
 * FR-2.7 不允许手工输入品牌），写操作仅 ADMIN——故 {@code @RequireRole} 加在<b>方法</b>上，
 * 不能加在类上，否则查询接口会把其他三个角色一并挡掉。</p>
 */
@Validated
@RestController
@RequestMapping("/brands")
public class BrandController {

    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    /** 品牌分页列表（名称模糊、状态筛选） */
    @GetMapping
    public Result<PageResult<BrandVO>> page(@Valid BrandQuery query) {
        return Result.success(brandService.pageQuery(query));
    }

    /** 品牌下拉选项：仅启用，不分页、不截断 */
    @GetMapping("/options")
    public Result<List<BrandOptionVO>> options() {
        return Result.success(brandService.listOptions());
    }

    /** 品牌详情 */
    @GetMapping("/{id}")
    public Result<BrandVO> detail(@PathVariable Long id) {
        return Result.success(brandService.getDetail(id));
    }

    /** 新增品牌 */
    @RequireRole(Role.ADMIN)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<BrandVO> create(@Valid @RequestBody BrandForm form) {
        return Result.success("新增成功", brandService.create(form));
    }

    /** 修改品牌资料（名称/排序/备注/Logo；状态走 PATCH） */
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}")
    public Result<BrandVO> update(@PathVariable Long id, @Valid @RequestBody BrandForm form) {
        return Result.success("修改成功", brandService.updateProfile(id, form));
    }

    /** 启用/停用品牌（被车型引用后只能停用，FR-9.6） */
    @RequireRole(Role.ADMIN)
    @PatchMapping("/{id}")
    public Result<BrandVO> patchStatus(@PathVariable Long id,
                                       @Valid @RequestBody StatusPatchForm form) {
        return Result.success("修改成功", brandService.patchStatus(id, form));
    }

    /** 删除品牌（逻辑删除；其下有车型时拒绝，须先删车型） */
    @RequireRole(Role.ADMIN)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        brandService.delete(id);
        return Result.success("删除成功", null);
    }
}

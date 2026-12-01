package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.CustomerAssignForm;
import com.carsales.dto.CustomerForm;
import com.carsales.dto.CustomerQuery;
import com.carsales.dto.FollowRecordForm;
import com.carsales.service.CustomerService;
import com.carsales.vo.CustomerVO;
import com.carsales.vo.FollowRecordVO;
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
 * 客户与跟进接口（需求 5.3，FR-3.1 ~ FR-3.8）。
 *
 * <p>契约：{@code docs/api/06-客户管理-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/customer.js}。</p>
 *
 * <p>角色维度在方法级 {@code @RequireRole} 声明；数据归属（SALES 本人）在 Service 层校验。</p>
 */
@Validated
@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /** 分页查询客户（四角色可查；SALES 服务端强制本人） */
    @GetMapping
    public Result<PageResult<CustomerVO>> page(@Valid CustomerQuery query) {
        return Result.success(customerService.pageQuery(query));
    }

    /** 客户详情（含跟进记录；STOCK 不返回跟进） */
    @GetMapping("/{id}")
    public Result<CustomerVO> detail(@PathVariable Long id) {
        return Result.success(customerService.getDetail(id));
    }

    /** 新增客户（ADMIN 可分配归属、SALES 默认本人） */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<CustomerVO> create(@Valid @RequestBody CustomerForm form) {
        return Result.success("客户创建成功", customerService.create(form));
    }

    /** 编辑客户（不更新归属与状态） */
    @PutMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<CustomerVO> update(@PathVariable Long id, @Valid @RequestBody CustomerForm form) {
        return Result.success("修改成功", customerService.update(id, form));
    }

    /** 删除客户（已关联订单禁删） */
    @DeleteMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return Result.success("删除成功", null);
    }

    /** 转移归属（仅 ADMIN，FR-3.4） */
    @PatchMapping("/{id}/assign")
    @RequireRole(Role.ADMIN)
    public Result<CustomerVO> assign(@PathVariable Long id, @Valid @RequestBody CustomerAssignForm form) {
        return Result.success("归属已转移", customerService.assign(id, form));
    }

    /** 跟进记录列表（STOCK 无权限） */
    @GetMapping("/{id}/follow-ups")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<List<FollowRecordVO>> followUps(@PathVariable Long id) {
        return Result.success(customerService.listFollowUps(id));
    }

    /** 新增跟进记录 */
    @PostMapping("/{id}/follow-ups")
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<FollowRecordVO> addFollowUp(@PathVariable Long id,
                                              @Valid @RequestBody FollowRecordForm form) {
        return Result.success("跟进已登记", customerService.addFollowUp(id, form));
    }
}

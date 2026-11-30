package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.EmployeeForm;
import com.carsales.dto.EmployeePatchForm;
import com.carsales.dto.EmployeeQuery;
import com.carsales.service.EmployeeService;
import com.carsales.vo.EmployeeCreateVO;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.ResetPasswordVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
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

/**
 * 员工管理接口（需求 5.9，FR-9.1 ~ FR-9.3）。
 *
 * <p>接口契约：{@code docs/api/03-员工管理-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/employee.js}。</p>
 *
 * <p>权限：仅 ADMIN（需求 3.2 权限矩阵），类级 {@code @RequireRole} 统一声明。
 * <b>不提供 DELETE 接口</b>——FR-9.2 离职置停用，禁止删除账号。</p>
 */
@Validated
@RestController
@RequestMapping("/employees")
@RequireRole(Role.ADMIN)
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /** 分页查询员工（姓名/账号模糊、角色、状态筛选） */
    @GetMapping
    public Result<PageResult<EmployeeVO>> page(@Valid EmployeeQuery query) {
        return Result.success(employeeService.pageQuery(query));
    }

    /** 员工详情 */
    @GetMapping("/{id}")
    public Result<EmployeeVO> detail(@PathVariable Long id) {
        return Result.success(employeeService.getDetail(id));
    }

    /**
     * 新增员工。密码由服务端取配置初始密码，响应中一次性返回明文供管理员转告。
     * POST 新增资源返回 201（CLAUDE.md 2.3）。
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<EmployeeCreateVO> create(@Valid @RequestBody EmployeeForm form) {
        return Result.success("员工创建成功，请将初始密码告知本人", employeeService.create(form));
    }

    /** 全量修改基本资料（姓名/电话/备注；账号不可改，角色/状态走 PATCH） */
    @PutMapping("/{id}")
    public Result<EmployeeVO> update(@PathVariable Long id, @Valid @RequestBody EmployeeForm form) {
        return Result.success("修改成功", employeeService.updateProfile(id, form));
    }

    /**
     * 部分修改状态/角色（CLAUDE.md 2.3 PATCH 示例场景）。
     * 含「最后一名在职 ADMIN」与「不得操作自己」两道保护。
     */
    @PatchMapping("/{id}")
    public Result<EmployeeVO> patch(@PathVariable Long id,
                                    @Valid @RequestBody EmployeePatchForm form) {
        return Result.success("修改成功", employeeService.patch(id, form));
    }

    /** 重置密码为初始密码（命令式接口；被重置者旧 token 立即失效） */
    @PostMapping("/{id}/reset-password")
    public Result<ResetPasswordVO> resetPassword(@PathVariable Long id) {
        return Result.success("密码已重置，请将初始密码告知本人", employeeService.resetPassword(id));
    }
}

package com.carsales.controller;

import com.carsales.annotation.Anonymous;
import com.carsales.common.results.Result;

import com.carsales.common.results.ResultCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.constraints.NotBlank;

/**
 * 骨架健康检查（Skeleton Probe）。
 *
 * <p>用于开发期验证「启动 + 数据库连通 + 全局前缀 /api + 拦截器 / 全局异常」链路是否正常，
 * 一期各业务 Controller 落地后整体删除本类。</p>
 */
@RestController
@RequestMapping("/system")
public class HealthController {

    private final com.carsales.service.EmployeeService employeeService;

    public HealthController(com.carsales.service.EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /** 匿名接口：返回员工总数，验证数据库连通 */
    @Anonymous
    @GetMapping("/health")
    public Result<String> health() {
        return Result.success("ok, employees=" + employeeService.count());
    }

    /**
     * 仅供联调的自检接口：验证 {@code @RequireRole} 角色拦截器与 401 分支。
     *
     * <p>注意：这里没有 {@code @Anonymous}，请求必须携带有效 token，
     * 且角色必须为 ADMIN。</p>
     */
    @com.carsales.annotation.RequireRole(com.carsales.common.enums.Role.ADMIN)
    @GetMapping("/admin-check")
    public Result<String> adminCheck() {
        return Result.success("admin-ok");
    }

    /** 仅供联调：验证参数校验失败时返回 400 + 第一条错误 */
    @Anonymous
    @GetMapping("/param-check")
    public Result<String> paramCheck(
            @RequestParam @NotBlank(message = "name 不能为空") String name) {
        if (name.isEmpty()) {
            throw new com.carsales.common.exception.BizException(ResultCode.PARAM_INVALID);
        }
        return Result.success(name);
    }
}
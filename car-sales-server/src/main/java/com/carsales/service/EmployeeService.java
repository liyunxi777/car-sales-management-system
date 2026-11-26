package com.carsales.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.carsales.entity.Employee;

/**
 * 员工服务。一期实现登录、账号状态、token 版本校验；
 * 员工 CRUD 在「员工管理」模块中补齐。
 */
public interface EmployeeService extends IService<Employee> {

    /**
     * 按 ID 查询员工（含账号/密码等登录字段），供拦截器使用。
     *
     * <p>与 {@code getById} 的区别：此处需要拿到全部字段且不信任登录态，
     * 但同样遵守逻辑删除过滤。</p>
     */
    Employee getByIdIgnoreStatus(Long id);
}
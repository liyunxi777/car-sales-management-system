package com.carsales.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.entity.Employee;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.service.EmployeeService;
import org.springframework.stereotype.Service;

/**
 * 员工服务实现。
 */
@Service
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements EmployeeService {

    @Override
    public Employee getByIdIgnoreStatus(Long id) {
        if (id == null) {
            return null;
        }
        return this.getById(id);
    }
}
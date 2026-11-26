package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carsales.entity.Employee;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工 Mapper。复杂查询（如带部门统计的列表）写 XML：
 * {@code src/main/resources/mapper/EmployeeMapper.xml}。
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {
}
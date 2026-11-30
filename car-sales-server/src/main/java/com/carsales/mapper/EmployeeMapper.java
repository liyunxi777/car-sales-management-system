package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carsales.entity.Employee;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工 Mapper。复杂查询写 XML：{@code src/main/resources/mapper/EmployeeMapper.xml}。
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {

    /**
     * 统计「在职管理员」数量，并对这些行加排他锁（{@code SELECT ... FOR UPDATE}）。
     *
     * <p><b>为什么必须加锁</b>：管理员保护规则是「系统至少保留一名在职 ADMIN」，
     * 若只做普通 COUNT 校验，两个管理员同时互相停用时，各自都会看到「还有另一名管理员」
     * 而双双通过，提交后系统零管理员、无人能进后台。</p>
     *
     * <p>加锁后并发事务在此串行：后到者会阻塞至前者提交，再读到最新计数，
     * 从而正确拒绝。必须在事务内调用，否则锁在语句结束即释放。</p>
     *
     * @return 当前在职且未逻辑删除的 ADMIN 数量
     */
    int countActiveAdminsForUpdate();
}

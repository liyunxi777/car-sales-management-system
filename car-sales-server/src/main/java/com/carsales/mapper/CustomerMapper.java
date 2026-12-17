package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.CustomerQuery;
import com.carsales.entity.Customer;
import com.carsales.vo.CustomerVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 客户 Mapper。分页/详情带品牌名、车型名、销售名，走 XML 复杂查询。
 */
public interface CustomerMapper extends BaseMapper<Customer> {

    /**
     * 分页查询客户，LEFT JOIN 品牌/车型/员工带出名称。
     *
     * <p>{@code followStart}/{@code followEnd} 由 Service 按 Asia/Shanghai 的「今日」计算后传入，
     * 采用左闭右开区间；OVERDUE 只有上界（{@code followStart = null}）。
     * 时间边界放在 Java 侧计算，避免依赖数据库会话时区。</p>
     */
    IPage<CustomerVO> selectCustomerPage(Page<?> page,
                                         @Param("q") CustomerQuery q,
                                         @Param("followStart") LocalDateTime followStart,
                                         @Param("followEnd") LocalDateTime followEnd);

    /**
     * 客户详情（带品牌名/车型名/销售名）。
     */
    CustomerVO selectCustomerDetail(@Param("id") Long id);

    /**
     * 客户已关联的未删除订单数（删除前校验 FR-3.7 / 错误码 4013）。
     *
     * <p>刻意用 SQL 而非引入订单模块：二期订单 Java 代码尚未落地，
     * 直接按表统计即可，避免客户模块反向依赖订单实体。</p>
     */
    Long countOrderByCustomer(@Param("customerId") Long customerId);
}

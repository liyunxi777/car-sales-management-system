package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.OrderQuery;
import com.carsales.entity.SalesOrder;
import com.carsales.vo.SalesOrderVO;
import org.apache.ibatis.annotations.Param;

/**
 * 销售订单 Mapper。分页/详情带客户、车辆、销售名，走 XML 复杂查询。
 */
public interface SalesOrderMapper extends BaseMapper<SalesOrder> {

    /** 分页查询订单，LEFT JOIN 客户/车辆/车型/品牌/员工带出名称 */
    IPage<SalesOrderVO> selectOrderPage(Page<?> page, @Param("q") OrderQuery q);

    /** 订单详情（带名称） */
    SalesOrderVO selectOrderDetail(@Param("id") Long id);

    /**
     * 查询指定前缀下最大的订单号（生成订单号用，CLAUDE.md 3.4）。
     *
     * @param prefix 如 {@code DD20261201}
     */
    String selectMaxOrderNo(@Param("prefix") String prefix);
}

package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.OrderAuditForm;
import com.carsales.dto.OrderCancelForm;
import com.carsales.dto.OrderDeliveryForm;
import com.carsales.dto.OrderForm;
import com.carsales.dto.OrderQuery;
import com.carsales.vo.OrderLogVO;
import com.carsales.vo.SalesOrderVO;

import java.util.List;

/**
 * 销售订单服务（FR-5.1 ~ FR-5.9）。契约见 docs/api/07-销售订单-接口契约.md。
 *
 * <p>状态机与防一车多卖红线见 CLAUDE.md 3.1/3.2。</p>
 */
public interface SalesOrderService {

    /** 分页查询订单（SALES 服务端强制本人） */
    PageResult<SalesOrderVO> pageQuery(OrderQuery query);

    /** 订单详情 */
    SalesOrderVO getDetail(Long id);

    /** 创建草稿（不占用车辆，FR-5.1） */
    SalesOrderVO create(OrderForm form);

    /** 编辑（草稿/已驳回，FR-5.7） */
    SalesOrderVO update(Long id, OrderForm form);

    /** 删除（草稿/已驳回） */
    void delete(Long id);

    /** 流转日志 */
    List<OrderLogVO> listLogs(Long orderId);

    /** 提交审核（原子占车） */
    SalesOrderVO submit(Long id);

    /** 审核（通过/驳回） */
    SalesOrderVO audit(Long id, OrderAuditForm form);

    /** 撤回（待审核→草稿，释放车辆） */
    SalesOrderVO withdraw(Long id);

    /** 收款确认（已审核→已完成，车辆已售、客户已成交） */
    SalesOrderVO paymentConfirm(Long id);

    /** 取消（释放车辆） */
    SalesOrderVO cancel(Long id, OrderCancelForm form);

    /** 交车登记 */
    SalesOrderVO delivery(Long id, OrderDeliveryForm form);
}

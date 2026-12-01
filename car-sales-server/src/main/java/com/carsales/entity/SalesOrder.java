package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.OrderStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售订单，对应表 t_sales_order（FR-5.1 ~ FR-5.9）。
 *
 * <p>状态机见 CLAUDE.md 3.1；防一车多卖见 CLAUDE.md 3.2（车辆占用用
 * {@code UPDATE ... WHERE status=在库} 原子更新，订单自身用 {@code version}
 * 乐观锁防并发状态流转）。{@code order_no} 全局唯一且永不复用。</p>
 */
@Getter
@Setter
@TableName("t_sales_order")
public class SalesOrder extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 订单号 DD+yyyyMMdd+4 位流水，全局唯一 */
    private String orderNo;

    /** 客户 ID */
    private Long customerId;

    /** 车辆 ID */
    private Long vehicleId;

    /** 销售顾问 ID（订单创建人） */
    private Long salesId;

    /** 成交价（元），以订单为准 */
    private BigDecimal dealPrice;

    /** 定金金额（元，P1） */
    private BigDecimal depositAmount;

    /** 优惠金额（元，P1） */
    private BigDecimal discountAmount;

    /** 订单状态 */
    private OrderStatus status;

    /** 审核管理员 ID */
    private Long auditBy;

    /** 审核意见（驳回原因必填） */
    private String auditRemark;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 最近一次提交时间 */
    private LocalDateTime submitTime;

    /** 收款确认（完成）时间 */
    private LocalDateTime completeTime;

    /** 取消操作人员工 ID */
    private Long cancelBy;

    /** 取消时间 */
    private LocalDateTime cancelTime;

    /** 取消原因 */
    private String cancelReason;

    /** 是否已交车：1 已交车、0 未交车 */
    private Integer delivered;

    /** 交车日期（delivered=1 时必填） */
    private LocalDate deliveryDate;

    /** 交车登记人员工 ID */
    private Long deliveryBy;

    /** 交车登记时间 */
    private LocalDateTime deliveryTime;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号（状态流转防并发） */
    @Version
    private Integer version;
}

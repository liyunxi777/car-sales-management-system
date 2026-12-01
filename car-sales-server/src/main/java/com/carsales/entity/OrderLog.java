package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.OrderAction;
import lombok.Getter;
import lombok.Setter;

/**
 * 订单流转日志，对应表 t_order_log（CLAUDE.md 3.1：每次状态/关键动作写一条）。
 */
@Getter
@Setter
@TableName("t_order_log")
public class OrderLog extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 订单 ID */
    private Long orderId;

    /** 操作类型 */
    private OrderAction action;

    /** 操作前订单状态编码 */
    private Integer beforeStatus;

    /** 操作后订单状态编码 */
    private Integer afterStatus;

    /** 操作人员工 ID */
    private Long operatorId;

    /** 备注（驳回原因、取消原因等） */
    private String remark;
}

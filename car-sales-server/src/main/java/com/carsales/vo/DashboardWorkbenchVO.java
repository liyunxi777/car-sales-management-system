package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 首页工作台聚合出参（契约 docs/api/13-首页工作台-接口契约.md）。
 *
 * <p>按角色只返回该角色可见的字段，<b>不可见字段保持 {@code null}</b>，不得用 0 冒充。
 * 前端据此决定是否渲染卡片：{@code null} 表示当前角色没有该指标，而非「数量为 0」。</p>
 */
@Getter
@Setter
public class DashboardWorkbenchVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 今日待跟进客户数（跟进中且下次跟进时间在今日。ADMIN/SALES） */
    private Long followToday;

    /** 已逾期跟进客户数（跟进中且下次跟进时间早于今日。ADMIN/SALES） */
    private Long followOverdue;

    /** 客户总数（ADMIN/SALES，SALES 仅本人） */
    private Long customerTotal;

    /** 草稿订单数（ADMIN/SALES，SALES 仅本人） */
    private Long orderDraft;

    /** 待审核订单数（ADMIN/SALES/FINANCE） */
    private Long orderPending;

    /** 已审核（待收款）订单数（ADMIN/SALES/FINANCE） */
    private Long orderAudited;

    /** 已完成订单数（ADMIN/SALES/FINANCE） */
    private Long orderCompleted;

    /** 在库车辆数（ADMIN/STOCK） */
    private Long vehicleInStock;

    /** 已预定车辆数（ADMIN/STOCK） */
    private Long vehicleReserved;

    /** 未处理库存预警数（ADMIN/STOCK） */
    private Long alertUnhandled;
}

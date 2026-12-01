package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 订单分页查询入参（FR-5.2）。
 *
 * <p>SALES 数据范围（本人）在 Service 层强制，前端传入的 salesId 无效。</p>
 */
@Getter
@Setter
public class OrderQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 订单号/客户姓名/客户电话 关键字（模糊） */
    private String keyword;

    /** 订单状态：1 草稿 2 待审核 3 已审核 4 已完成 5 已驳回 6 已取消 */
    private Integer status;

    /** 销售顾问 ID（ADMIN/FINANCE 筛选用） */
    private Long salesId;

    /** 创建时间起（yyyy-MM-dd，可选） */
    private String startTime;

    /** 创建时间止（yyyy-MM-dd，可选） */
    private String endTime;
}

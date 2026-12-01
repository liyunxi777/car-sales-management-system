package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 回访记录分页查询入参（FR-7.4）。
 */
@Getter
@Setter
public class RevisitRecordQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 满意度：1~4 */
    private Integer satisfaction;

    /** 回访时间起（yyyy-MM-dd HH:mm:ss 或 yyyy-MM-dd） */
    private String visitTimeStart;

    /** 回访时间止 */
    private String visitTimeEnd;

    /** 订单 ID（可选） */
    private Long orderId;

    /** 归属销售顾问 ID（ADMIN/FINANCE 筛选用） */
    private Long salesId;
}

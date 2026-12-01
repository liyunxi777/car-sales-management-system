package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 回访任务分页查询入参（FR-7.4）。
 */
@Getter
@Setter
public class RevisitTaskQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 任务状态：1 待回访、2 已回访待关闭、3 已关闭 */
    private Integer status;

    /** 归属销售顾问 ID（ADMIN/FINANCE 筛选用） */
    private Long salesId;

    /** 计划回访日期起（yyyy-MM-dd） */
    private String planDateStart;

    /** 计划回访日期止（yyyy-MM-dd） */
    private String planDateEnd;
}

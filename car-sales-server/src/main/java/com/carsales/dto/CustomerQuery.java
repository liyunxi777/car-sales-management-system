package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 客户分页查询入参（FR-3.2）。
 */
@Getter
@Setter
public class CustomerQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 姓名/电话关键字（模糊） */
    private String keyword;

    /** 意向等级 H/A/B/C */
    private String intentLevel;

    /** 客户状态：1 跟进中 / 2 已成交 / 3 已流失 */
    private Integer status;

    /** 客户来源：1~5 */
    private Integer source;

    /** 归属销售顾问 ID（ADMIN 筛选用） */
    private Long salesId;
}

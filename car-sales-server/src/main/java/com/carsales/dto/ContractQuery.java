package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 合同分页查询入参（FR-6.3）。
 */
@Getter
@Setter
public class ContractQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 合同编号/订单号/客户姓名 关键字（模糊） */
    private String keyword;

    /** 合同状态：1 待签 / 2 已签 / 3 已作废 */
    private Integer status;

    /** 销售顾问 ID（ADMIN/FINANCE 筛选用） */
    private Long salesId;

    /** 签约日期起（yyyy-MM-dd，可选） */
    private String signDateStart;

    /** 签约日期止（yyyy-MM-dd，可选） */
    private String signDateEnd;
}

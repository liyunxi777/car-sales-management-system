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

    /** 意向车型 ID（精确；首页车型维度下钻用） */
    private Long modelId;

    /**
     * 跟进到期筛选：TODAY 今日待跟进 / OVERDUE 已逾期 / 空 不过滤（FR-3.6）。
     *
     * <p>仅接受这两个大写字符串常量（见 {@link com.carsales.service.CustomerService}），
     * 非法值由 Service 抛 3001，不静默退化为全量查询。</p>
     */
    private String followDue;
}

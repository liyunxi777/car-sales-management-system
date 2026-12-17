package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 库存预警分页查询入参（FR-4.4）。
 */
@Getter
@Setter
public class StockAlertQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 处理状态编码：1 未处理、2 已处理 */
    private Integer handleStatus;

    /** 预警类型编码：1 低于下限、2 高于上限 */
    private Integer alertType;

    /** 车型 ID（精确；首页/车型维度下钻用） */
    private Long modelId;
}

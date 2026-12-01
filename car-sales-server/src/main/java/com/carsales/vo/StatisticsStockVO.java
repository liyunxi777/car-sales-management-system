package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 库存统计 VO（FR-10.5）。
 */
@Getter
@Setter
public class StatisticsStockVO {

    /** 在库车辆总数 */
    private Long totalStock;

    /** 库存总值（按销售价估算，元） */
    private String totalStockValue;

    /** 预警车型数（未处理预警） */
    private Long alertCount;

    /** 各车型在库数（name=车型，value=在库数，amount=库存值） */
    private List<NameValueVO> byModel;
}

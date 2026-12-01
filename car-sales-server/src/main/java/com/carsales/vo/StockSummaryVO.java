package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 库存汇总出参（FR-4.2）：按车型统计在库数量。
 */
@Getter
@Setter
public class StockSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 车型 ID */
    private Long modelId;

    /** 品牌名 */
    private String brandName;

    /** 车型名 */
    private String modelName;

    /** 在库数量（status = 1） */
    private Long inStockCount;
}

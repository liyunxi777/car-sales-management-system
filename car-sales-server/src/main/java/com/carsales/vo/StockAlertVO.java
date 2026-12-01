package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 库存预警出参（FR-4.4）。契约见 docs/api/05-车辆档案与库存-接口契约.md §三。
 */
@Getter
@Setter
public class StockAlertVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 预警 ID */
    private Long id;

    /** 车型 ID */
    private Long modelId;

    /** 品牌名 */
    private String brandName;

    /** 车型名 */
    private String modelName;

    /** 预警类型编码：1 低于下限、2 高于上限 */
    private Integer alertType;

    /** 预警类型名称 */
    private String alertTypeName;

    /** 触发时在库数量 */
    private Integer currentStock;

    /** 触发时阈值 */
    private Integer thresholdValue;

    /** 处理状态编码：1 未处理、2 已处理 */
    private Integer handleStatus;

    /** 处理状态名称 */
    private String handleStatusName;

    /** 触发时间 */
    private LocalDateTime alertTime;

    /** 处理人员工 ID */
    private Long handledBy;

    /** 处理人姓名 */
    private String handledByName;

    /** 处理时间 */
    private LocalDateTime handledTime;

    /** 处理说明 */
    private String remark;
}

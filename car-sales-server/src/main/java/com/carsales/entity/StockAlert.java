package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.AlertHandleStatus;
import com.carsales.common.enums.AlertType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 库存预警，对应表 t_stock_alert（FR-4.3 / FR-4.4）。
 *
 * <p>唯一约束 {@code uk_model_type (model_id, alert_type)}：一个车型同一类型只保留一条当前预警
 * （CLAUDE.md 2.5），触发用 upsert，禁止每次触发新增一行。</p>
 */
@Getter
@Setter
@TableName("t_stock_alert")
public class StockAlert extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 车型 ID */
    private Long modelId;

    /** 预警类型：1 低于下限、2 高于上限 */
    private AlertType alertType;

    /** 触发时的在库数量 */
    private Integer currentStock;

    /** 触发时的阈值（车型配置或系统默认） */
    private Integer thresholdValue;

    /** 处理状态：1 未处理、2 已处理 */
    private AlertHandleStatus handleStatus;

    /** 最近一次触发时间 */
    private LocalDateTime alertTime;

    /** 处理人员工 ID */
    private Long handledBy;

    /** 处理时间 */
    private LocalDateTime handledTime;

    /** 处理说明 */
    private String remark;

    /** 乐观锁版本号 */
    private Integer version;
}

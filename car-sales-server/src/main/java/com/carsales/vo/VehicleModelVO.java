package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车型出参（FR-9.5 / FR-9.7）。契约见 docs/api/04-品牌车型分类-接口契约.md §三。
 *
 * <p>{@code priceMin}/{@code priceMax} 由 Jackson 全局 {@code ToStringSerializer}
 * 序列化为字符串，前端按字符串处理（CLAUDE.md 2.3 / 2.9）。</p>
 *
 * <p>{@code brandName}、{@code effectiveAlertMin/Max}、{@code referenced}、
 * {@code vehicleCount} 不在 XML resultMap 中，由 Service 层填充。</p>
 */
@Getter
@Setter
public class VehicleModelVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 车型 ID */
    private Long id;

    /** 所属品牌 ID */
    private Long brandId;

    /** 所属品牌名称，由 SQL LEFT JOIN 带出；品牌异常缺失时为 null */
    private String brandName;

    /** 车型名称 */
    private String modelName;

    /** 指导价下限（元），可为 null */
    private BigDecimal priceMin;

    /** 指导价上限（元），可为 null */
    private BigDecimal priceMax;

    /** 库存预警下限原值；null 表示未配置 */
    private Integer stockAlertMin;

    /** 库存预警上限原值；null 表示未配置 */
    private Integer stockAlertMax;

    /**
     * 实际生效的预警下限（未配置时取 {@code app.stock.default-alert-min}）。
     *
     * <p>由后端统一算好下发，避免每个前端页面各读一份默认值配置而与后端漂移
     * （FR-9.7「未配置时用系统默认值兜底」）。</p>
     */
    private Integer effectiveAlertMin;

    /** 实际生效的预警上限（未配置时取 {@code app.stock.default-alert-max}） */
    private Integer effectiveAlertMax;

    /** 启用状态：1 启用、0 停用 */
    private Integer status;

    /** 状态中文名，取字典 EnableStatus */
    private String statusName;

    /** 备注，可为 null */
    private String remark;

    /** 是否已被车辆档案引用；true 时不可删除（3013）、不可改所属品牌（3015） */
    private Boolean referenced;

    /** 引用该车型的未删除车辆数 */
    private Long vehicleCount;

    /** 创建时间 */
    private LocalDateTime createTime;
}

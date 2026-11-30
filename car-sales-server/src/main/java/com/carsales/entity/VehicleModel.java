package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.EnableStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 车型，对应表 t_vehicle_model。
 *
 * <p>唯一约束 {@code uk_model_brand_name (brand_id, model_name, deleted)}：
 * 同一品牌下车型名唯一（CLAUDE.md 2.5）。跨品牌允许重名（如不同品牌都有「经典版」）。</p>
 *
 * <p>预警阈值 {@code stockAlertMin/Max} 允许为 null，表示「未配置」，
 * 此时库存预警按 {@code app.stock.default-alert-min/max} 兜底（FR-9.7）。
 * 因此不可用 0 表示未配置——0 是合法阈值（意味着该车型不允许有库存）。</p>
 *
 * <p>不建物理外键到 t_brand（CLAUDE.md 2.5），关联关系在 Service 层校验。</p>
 */
@Getter
@Setter
@TableName("t_vehicle_model")
public class VehicleModel extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 所属品牌 ID */
    private Long brandId;

    /** 车型名称，同一品牌下唯一 */
    private String modelName;

    /** 指导价区间下限（元），可为 null 表示未提供 */
    private BigDecimal priceMin;

    /** 指导价区间上限（元），可为 null 表示未提供 */
    private BigDecimal priceMax;

    /** 库存预警下限；null = 未配置，走系统默认值（FR-9.7） */
    private Integer stockAlertMin;

    /** 库存预警上限；null = 未配置，走系统默认值 */
    private Integer stockAlertMax;

    /** 启用状态：1 启用、0 停用 */
    private EnableStatus status;

    /** 备注 */
    private String remark;
}

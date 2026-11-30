package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 车型下拉选项（`GET /api/vehicle-models/options`），仅返回启用车型。
 *
 * <p>除 id/name 外一并下发指导价与预警阈值：车辆录入表单可用指导价预填（FR-2.1），
 * 库存预警可直接取阈值而不必再查一次车型详情（见契约 §五.10）。</p>
 */
@Getter
@Setter
public class ModelOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 车型 ID */
    private Long id;

    /** 所属品牌 ID */
    private Long brandId;

    /** 车型名称 */
    private String modelName;

    /** 指导价下限（元），序列化为字符串 */
    private BigDecimal priceMin;

    /** 指导价上限（元），序列化为字符串 */
    private BigDecimal priceMax;

    /** 库存预警下限原值；null 表示未配置，走系统默认值 */
    private Integer stockAlertMin;

    /** 库存预警上限原值；null 同上 */
    private Integer stockAlertMax;
}

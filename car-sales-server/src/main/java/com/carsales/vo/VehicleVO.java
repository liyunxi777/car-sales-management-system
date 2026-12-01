package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆出参（FR-2.1 / FR-2.4 / FR-2.5）。契约见 docs/api/05-车辆档案与库存-接口契约.md §三。
 *
 * <p>{@code guidePrice}/{@code salePrice} 由 Jackson 全局 {@code ToStringSerializer}
 * 序列化为字符串（CLAUDE.md 2.3）。{@code brandName}/{@code modelName} 及
 * 各 {@code *Name} 译码字段由 Service 层填充。</p>
 */
@Getter
@Setter
public class VehicleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 车辆 ID */
    private Long id;

    /** 车型 ID */
    private Long modelId;

    /** 品牌 ID */
    private Long brandId;

    /** 品牌名 */
    private String brandName;

    /** 车型名 */
    private String modelName;

    /** 车架号 VIN */
    private String vinCode;

    /** 车身颜色 */
    private String color;

    /** 燃油类型编码 */
    private Integer fuelType;

    /** 燃油类型名称 */
    private String fuelTypeName;

    /** 变速箱类型编码 */
    private Integer gearboxType;

    /** 变速箱类型名称 */
    private String gearboxTypeName;

    /** 指导价（元） */
    private BigDecimal guidePrice;

    /** 档案销售价（元） */
    private BigDecimal salePrice;

    /** 发动机号 */
    private String engineNo;

    /** 生产日期 */
    private LocalDate produceDate;

    /** 入库日期 */
    private LocalDate inboundDate;

    /** 库存状态编码 */
    private Integer status;

    /** 库存状态名称 */
    private String statusName;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

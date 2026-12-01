package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 车辆分页查询入参（FR-2.4）。
 *
 * <p>{@code vinCode} 为 VIN 关键字（LIKE），其余为等值过滤。
 * 颜色为字符串等值匹配，不做字典枚举（车身颜色自由文本，见需求 FR-2.1）。</p>
 */
@Getter
@Setter
public class VehicleQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 品牌 ID（精确） */
    private Long brandId;

    /** 车型 ID（精确） */
    private Long modelId;

    /** 车身颜色（精确） */
    private String color;

    /** 库存状态编码（精确）：1 在库、2 已预定、3 已售、4 停售 */
    private Integer status;

    /** VIN 关键字（模糊） */
    private String vinCode;
}

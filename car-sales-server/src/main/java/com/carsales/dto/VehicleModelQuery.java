package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 车型分页查询入参（`GET /api/vehicle-models`）。
 */
@Getter
@Setter
public class VehicleModelQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 按品牌过滤，可为空表示不限 */
    private Long brandId;

    /** 车型名称模糊匹配，可为空 */
    private String keyword;

    /** 启用状态：1 启用、0 停用，可为空表示不限 */
    private Integer status;
}

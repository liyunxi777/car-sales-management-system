package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 品牌分页查询入参（`GET /api/brands`）。
 */
@Getter
@Setter
public class BrandQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 品牌名称模糊匹配，可为空 */
    private String keyword;

    /** 启用状态：1 启用、0 停用，可为空表示不限 */
    private Integer status;
}

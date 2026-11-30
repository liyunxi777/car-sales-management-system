package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 品牌下拉选项（`GET /api/brands/options`）。
 *
 * <p>刻意与分页列表分开建模且<b>不分页、不截断</b>：下拉框被静默截断会导致
 * 用户选不到自己的品牌，这类问题很难排查（见契约 §四.3）。</p>
 */
@Getter
@Setter
public class BrandOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 品牌 ID */
    private Long id;

    /** 品牌名称 */
    private String brandName;
}

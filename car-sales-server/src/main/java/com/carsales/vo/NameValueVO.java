package com.carsales.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 通用「名称 - 数值」统计项，用于维度拆分（按品牌/车型/销售/意向/来源/满意度等）。
 *
 * <p>{@code value} 与 {@code value2} 为字符串金额/整数，避免 JS 精度问题（CLAUDE.md 2.3）。</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NameValueVO {

    /** 维度名称（品牌名/车型名/销售姓名/字典中文名） */
    private String name;

    /** 数值（销量/客户数/次数等） */
    private Long value;

    /** 金额（成交额/库存总值等，可为空） */
    private String amount;
}

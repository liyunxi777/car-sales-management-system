package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单创建/编辑入参（FR-5.1）。
 *
 * <p>草稿不占用车辆；提交时原子占车（CLAUDE.md 3.2）。成交价以订单为准。</p>
 */
@Getter
@Setter
public class OrderForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 客户 ID（须为本人客户，SALES 强制） */
    @NotNull(message = "请选择客户")
    private Long customerId;

    /** 车辆 ID（须为在库） */
    @NotNull(message = "请选择车辆")
    private Long vehicleId;

    /** 成交价（元） */
    @NotNull(message = "请输入成交价")
    @DecimalMin(value = "0.01", message = "成交价必须大于 0")
    @Digits(integer = 10, fraction = 2, message = "成交价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal dealPrice;

    /** 定金金额（元，P1） */
    @DecimalMin(value = "0.00", message = "定金不能为负数")
    @Digits(integer = 10, fraction = 2, message = "定金整数部分最多 10 位、小数最多 2 位")
    private BigDecimal depositAmount;

    /** 优惠金额（元，P1） */
    @DecimalMin(value = "0.00", message = "优惠不能为负数")
    @Digits(integer = 10, fraction = 2, message = "优惠整数部分最多 10 位、小数最多 2 位")
    private BigDecimal discountAmount;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}

package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 合同创建/编辑入参（FR-6.2）。
 */
@Getter
@Setter
public class ContractForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单 ID（须为「已审核」「已完成」） */
    @NotNull(message = "请选择订单")
    private Long orderId;

    /** 合同编号（空则自动生成 HT+日期+流水） */
    private String contractNo;

    /** 合同成交价（元，默认取订单成交价） */
    @DecimalMin(value = "0.00", message = "成交价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "成交价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal dealPrice;

    /** 合同定金（元） */
    @DecimalMin(value = "0.00", message = "定金不能为负数")
    @Digits(integer = 10, fraction = 2, message = "定金整数部分最多 10 位、小数最多 2 位")
    private BigDecimal depositAmount;

    /** 签约日期 */
    @NotNull(message = "请选择签约日期")
    private LocalDate signDate;

    /** 约定交付日期（P1） */
    private LocalDate deliveryDate;

    /** 合同状态：1 待签 / 2 已签 */
    private Integer status;

    /** 备注 */
    private String remark;
}

package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 车辆新增/编辑入参（FR-2.1 / FR-4.1）。
 *
 * <p>{@code vinCode} 仅新增时使用；编辑时 VIN 不可改（FR-2.6，后端忽略传入值并返回 3011）。
 * {@code status} 刻意不含——入库即「在库」，状态变更走订单流程（二期）。</p>
 */
@Getter
@Setter
public class VehicleForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 车型 ID，须存在且启用（FR-2.7） */
    @NotNull(message = "请选择车型")
    private Long modelId;

    /** 车架号 VIN，17 位（不含 I/O/Q） */
    @NotBlank(message = "请输入车架号 VIN")
    @Pattern(regexp = "^[A-HJ-NPR-Z0-9]{17}$", message = "VIN 须为 17 位字母/数字，且不含 I、O、Q")
    private String vinCode;

    /** 车身颜色 */
    @NotBlank(message = "请输入车身颜色")
    @Size(max = 32, message = "颜色长度不能超过 32 个字符")
    private String color;

    /** 燃油类型编码（FuelType） */
    @NotNull(message = "请选择燃油类型")
    private Integer fuelType;

    /** 变速箱类型编码（GearboxType） */
    @NotNull(message = "请选择变速箱类型")
    private Integer gearboxType;

    /** 指导价（元） */
    @NotNull(message = "请输入指导价")
    @DecimalMin(value = "0.00", message = "指导价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "指导价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal guidePrice;

    /** 档案销售价（元） */
    @NotNull(message = "请输入档案销售价")
    @DecimalMin(value = "0.00", message = "销售价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "销售价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal salePrice;

    /** 发动机号（P1） */
    @Size(max = 32, message = "发动机号长度不能超过 32 个字符")
    private String engineNo;

    /** 生产日期（P1） */
    private LocalDate produceDate;

    /** 入库日期（默认当天） */
    @NotNull(message = "请选择入库日期")
    private LocalDate inboundDate;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}

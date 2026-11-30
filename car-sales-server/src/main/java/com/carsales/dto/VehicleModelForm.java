package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 车型新增/修改入参（FR-9.5 / FR-9.7）。
 *
 * <p>{@code brandId} 在新增时必填；修改时若该车型已被车辆引用则<b>忽略传入值</b>，
 * 传入值与原值不同才报 3015（见契约 §五.12）——这样前端整表提交回传原值不会误报。</p>
 *
 * <p><b>刻意不含 status</b>：停用走 {@code PATCH}（同品牌，见契约 §五.13）。</p>
 *
 * <p>金额校验遵循 CLAUDE.md 2.4：{@code decimal(12,2)}、非负、整数最多 10 位小数最多 2 位。
 * 区间大小关系（min &lt;= max）数据库有 CHECK 约束，Service 仍显式校验以给出可读提示。</p>
 */
@Getter
@Setter
public class VehicleModelForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 所属品牌 ID */
    @NotNull(message = "请选择所属品牌")
    private Long brandId;

    /** 车型名称，同一品牌下唯一 */
    @NotBlank(message = "请输入车型名称")
    @Size(max = 64, message = "车型名称长度不能超过 64 个字符")
    private String modelName;

    /** 指导价区间下限（元），可为空 */
    @DecimalMin(value = "0.00", message = "指导价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "指导价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal priceMin;

    /** 指导价区间上限（元），可为空 */
    @DecimalMin(value = "0.00", message = "指导价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "指导价整数部分最多 10 位、小数最多 2 位")
    private BigDecimal priceMax;

    /** 库存预警下限；不传 = 未配置，走系统默认值兜底（FR-9.7） */
    @Min(value = 0, message = "库存预警下限不能为负数")
    private Integer stockAlertMin;

    /** 库存预警上限；不传 = 未配置，走系统默认值兜底 */
    @Min(value = 0, message = "库存预警上限不能为负数")
    private Integer stockAlertMax;

    /** 备注 */
    @Size(max = 255, message = "备注长度不能超过 255 个字符")
    private String remark;
}

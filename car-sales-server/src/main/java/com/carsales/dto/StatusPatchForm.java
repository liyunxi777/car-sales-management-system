package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 启用/停用入参（品牌与车型共用，`PATCH /api/brands/{id}`、`PATCH /api/vehicle-models/{id}`）。
 *
 * <p>独立于新增/修改表单：停用是独立业务动作（FR-9.6「被引用后只能停用」），
 * 若混在 {@code XxxForm} 里，前端整表提交时容易误改启用状态。</p>
 */
@Getter
@Setter
public class StatusPatchForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标状态：1 启用、0 停用（字典 EnableStatus） */
    @NotNull(message = "请指定目标状态")
    @Min(value = 0, message = "状态只能为 0（停用）或 1（启用）")
    @Max(value = 1, message = "状态只能为 0（停用）或 1（启用）")
    private Integer status;
}

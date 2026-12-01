package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 客户归属转移入参（FR-3.4，仅 ADMIN）。
 */
@Getter
@Setter
public class CustomerAssignForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标归属销售顾问 ID */
    @NotNull(message = "请选择归属销售顾问")
    private Long salesId;
}

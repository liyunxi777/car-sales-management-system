package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 订单审核入参（FR-5.3）。驳回时 reason 必填（CLAUDE.md 3.1）。
 */
@Getter
@Setter
public class OrderAuditForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否通过 */
    @NotNull(message = "请选择通过或驳回")
    private Boolean pass;

    /** 审核意见（驳回时必填） */
    private String reason;
}

package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 交车登记入参（FR-5.9）。交车日期不得早于完成日期（CLAUDE.md 3.3）。
 */
@Getter
@Setter
public class OrderDeliveryForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 交车日期 */
    @NotNull(message = "交车日期不能为空")
    private LocalDate deliveryDate;
}

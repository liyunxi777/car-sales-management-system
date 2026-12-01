package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 库存预警处理入参（FR-4.4 标记已处理）。
 */
@Getter
@Setter
public class StockAlertHandleForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 处理说明（选填） */
    @Size(max = 255, message = "处理说明长度不能超过 255 个字符")
    private String remark;
}

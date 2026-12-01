package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 订单取消入参（FR-5.7）。
 */
@Getter
@Setter
public class OrderCancelForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 取消原因 */
    private String reason;
}

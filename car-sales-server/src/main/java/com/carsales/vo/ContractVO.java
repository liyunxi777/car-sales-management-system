package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同出参（FR-6.2）。
 */
@Getter
@Setter
public class ContractVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String contractNo;

    private Long orderId;
    private String orderNo;

    private Long customerId;
    private String customerName;

    private Long vehicleId;
    private String vinCode;
    private String modelName;

    private BigDecimal dealPrice;
    private BigDecimal depositAmount;

    private LocalDate signDate;
    private LocalDate deliveryDate;

    private Integer status;
    private String statusName;

    private String filePath;
    private String fileName;

    /** 订单是否已交车（前端据此判断可编辑，FR-6.5） */
    private Integer orderDelivered;

    private String remark;
    private LocalDateTime createTime;
}

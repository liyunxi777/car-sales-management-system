package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售订单出参（FR-5.5）。金额字段由 Jackson 全局 ToStringSerializer 序列化为字符串。
 */
@Getter
@Setter
public class SalesOrderVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String orderNo;

    private Long customerId;
    private String customerName;
    private String customerPhone;

    private Long vehicleId;
    private String vinCode;
    private Long modelId;
    private String modelName;
    private String brandName;
    private String color;

    private Long salesId;
    private String salesName;

    private BigDecimal dealPrice;
    private BigDecimal depositAmount;
    private BigDecimal discountAmount;

    private Integer status;
    private String statusName;

    private Long auditBy;
    private String auditName;
    private String auditRemark;
    private LocalDateTime auditTime;

    private LocalDateTime submitTime;
    private LocalDateTime completeTime;

    private Long cancelBy;
    private LocalDateTime cancelTime;
    private String cancelReason;

    private Integer delivered;
    private LocalDate deliveryDate;
    private Long deliveryBy;
    private LocalDateTime deliveryTime;

    private String remark;
    private LocalDateTime createTime;
    private Integer version;
}

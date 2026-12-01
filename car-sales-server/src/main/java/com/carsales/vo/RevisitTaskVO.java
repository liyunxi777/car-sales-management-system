package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 回访任务 VO（关联订单号、客户、车辆、销售顾问）。
 */
@Getter
@Setter
public class RevisitTaskVO {

    private Long id;
    private Long orderId;
    private Long customerId;
    private Long salesId;
    private Integer status;
    private String statusName;
    private LocalDate planVisitDate;
    private Long lastRecordId;
    private Integer visitCount;
    private LocalDateTime closeTime;
    private Long closeBy;

    /** 关联信息 */
    private String orderNo;
    private String customerName;
    private String customerPhone;
    private String vinCode;
    private String modelName;
    private String salesName;
    private LocalDate deliveryDate;

    /** 关联回访记录列表（详情时填充） */
    private List<RevisitRecordVO> records;
}

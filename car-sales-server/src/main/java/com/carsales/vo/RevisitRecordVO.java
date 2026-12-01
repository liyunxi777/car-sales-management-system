package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 回访记录 VO（关联订单号、客户、回访人）。
 */
@Getter
@Setter
public class RevisitRecordVO {

    private Long id;
    private Long taskId;
    private Long orderId;
    private Long customerId;
    private Long visitBy;
    private LocalDateTime visitTime;
    private Integer visitWay;
    private String visitWayName;
    private Integer visitType;
    private String visitTypeName;
    private String content;
    private Integer satisfaction;
    private String satisfactionName;
    private Integer needFollow;

    /** 关联信息 */
    private String orderNo;
    private String customerName;
    private String visitByName;
}

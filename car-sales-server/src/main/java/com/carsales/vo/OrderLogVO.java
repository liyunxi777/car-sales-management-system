package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单流转日志出参（CLAUDE.md 3.1）。
 */
@Getter
@Setter
public class OrderLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long orderId;

    private Integer action;
    private String actionName;

    private Integer beforeStatus;
    private String beforeStatusName;

    private Integer afterStatus;
    private String afterStatusName;

    private Long operatorId;
    private String operatorName;

    private String remark;
    private LocalDateTime createTime;
}

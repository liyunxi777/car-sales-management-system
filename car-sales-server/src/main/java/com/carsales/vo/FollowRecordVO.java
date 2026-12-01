package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 客户跟进记录出参对象。
 */
@Getter
@Setter
public class FollowRecordVO {

    /** 记录 ID */
    private Long id;

    /** 客户 ID */
    private Long customerId;

    /** 客户姓名（独立跟进记录列表页展示，客户详情场景为 null） */
    private String customerName;

    /** 客户联系电话（独立跟进记录列表页展示，客户详情场景为 null） */
    private String customerPhone;

    /** 跟进人员工 ID */
    private Long salesId;

    /** 跟进人姓名 */
    private String salesName;

    /** 跟进方式编码 */
    private Integer followWay;

    /** 跟进方式名 */
    private String followWayName;

    /** 跟进内容 */
    private String content;

    /** 跟进时间 */
    private LocalDateTime followTime;

    /** 约定下次跟进时间 */
    private LocalDateTime nextFollowTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}

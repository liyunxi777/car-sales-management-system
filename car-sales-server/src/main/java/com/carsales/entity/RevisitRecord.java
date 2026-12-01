package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.FollowWay;
import com.carsales.common.enums.Satisfaction;
import com.carsales.common.enums.VisitType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 回访记录，对应表 t_revisit_record（FR-7.1 / FR-7.2）。
 *
 * <p>回访关联「已完成且已交车」的订单，同一订单可多次回访；
 * {@code task_id} 弱关联回访任务（历史回访可为空）。</p>
 */
@Getter
@Setter
@TableName("t_revisit_record")
public class RevisitRecord extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 回访任务 ID（无任务的历史回访可为空） */
    private Long taskId;

    /** 订单 ID */
    private Long orderId;

    /** 客户 ID */
    private Long customerId;

    /** 回访人员工 ID */
    private Long visitBy;

    /** 回访时间 */
    private LocalDateTime visitTime;

    /** 回访方式（取 FollowWay 字典） */
    private FollowWay visitWay;

    /** 回访类型（VisitType） */
    private VisitType visitType;

    /** 回访内容 */
    private String content;

    /** 满意度（Satisfaction） */
    private Satisfaction satisfaction;

    /** 是否需跟进处理：1 是、0 否 */
    private Integer needFollow;
}

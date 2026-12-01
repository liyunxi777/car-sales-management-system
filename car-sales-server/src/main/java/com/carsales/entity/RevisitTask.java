package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.VisitTaskStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 回访任务，对应表 t_revisit_task（FR-7.3）。
 *
 * <p>订单交车登记后自动生成一条「待回访」任务（CLAUDE.md 3.3 / FR-7.3）；
 * 唯一约束 {@code uk_revisit_order (order_id, deleted)} 保证一单仅一条任务。</p>
 */
@Getter
@Setter
@TableName("t_revisit_task")
public class RevisitTask extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 订单 ID */
    private Long orderId;

    /** 客户 ID */
    private Long customerId;

    /** 归属销售顾问 ID */
    private Long salesId;

    /** 任务状态：1 待回访、2 已回访待关闭、3 已关闭 */
    private VisitTaskStatus status;

    /** 计划回访日期（交车日期 + 回访间隔天数） */
    private LocalDate planVisitDate;

    /** 最近一次关联回访记录 ID */
    private Long lastRecordId;

    /** 已回访次数 */
    private Integer visitCount;

    /** 关闭时间 */
    private LocalDateTime closeTime;

    /** 关闭人员工 ID */
    private Long closeBy;

    /** 乐观锁版本号（防重复关闭/重复生成） */
    @Version
    private Integer version;
}

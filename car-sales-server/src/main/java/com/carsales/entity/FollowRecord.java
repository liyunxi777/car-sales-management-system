package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.FollowWay;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 客户跟进记录，对应表 t_follow_record（FR-3.5）。
 *
 * <p>同一客户可有多条跟进记录，按时间倒序展示。不建物理外键到客户表（CLAUDE.md 2.5），
 * 关联在 Service 层校验数据归属。</p>
 */
@Getter
@Setter
@TableName("t_follow_record")
public class FollowRecord extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 客户 ID */
    private Long customerId;

    /** 跟进人员工 ID */
    private Long salesId;

    /** 跟进方式：1 电话 / 2 微信 / 3 到店 / 4 试驾 / 5 其他 */
    private FollowWay followWay;

    /** 跟进内容 */
    private String content;

    /** 跟进时间 */
    private LocalDateTime followTime;

    /** 本次约定的下次跟进时间 */
    private LocalDateTime nextFollowTime;
}

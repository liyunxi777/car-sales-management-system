package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 站内消息，对应表 t_message（FR-11.3 ~ FR-11.6）。
 *
 * <p>先落库后推送（CLAUDE.md 3.7）：落库才是送达凭据，离线用户靠查询消息表补偿。
 * {@code eventType}/{@code bizType} 为字符串编码（EventType/BizType），直接用 String 存储。</p>
 */
@Getter
@Setter
@TableName("t_message")
public class Message extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 接收人员工 ID */
    private Long receiverId;

    /** 事件类型（EventType 字符串编码） */
    private String eventType;

    /** 消息标题 */
    private String title;

    /** 消息内容摘要 */
    private String content;

    /** 关联业务类型（BizType 字符串编码） */
    private String bizType;

    /** 关联业务 ID（弱关联） */
    private Long bizId;

    /** 是否已读：1 已读、0 未读 */
    private Integer isRead;

    /** 阅读时间 */
    private LocalDateTime readTime;

    /** 推送时间 */
    private LocalDateTime pushTime;
}

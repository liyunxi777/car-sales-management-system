package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 站内消息 VO（CLAUDE.md 2.7.1 消息结构）。
 *
 * <p>{@code messageId}/{@code bizId} 按字符串传输，避免 JS 精度丢失。</p>
 */
@Getter
@Setter
public class MessageVO {

    /** 消息 ID（BIGINT 转字符串） */
    private String messageId;

    /** 事件类型编码（EventType） */
    private String eventType;

    /** 标题 */
    private String title;

    /** 内容摘要 */
    private String content;

    /** 关联业务类型（BizType） */
    private String bizType;

    /** 关联业务 ID（字符串） */
    private String bizId;

    /** 是否已读：1 已读、0 未读 */
    private Integer isRead;

    /** 阅读时间 */
    private String readTime;

    /** 推送时间 yyyy-MM-dd HH:mm:ss */
    private String pushTime;
}

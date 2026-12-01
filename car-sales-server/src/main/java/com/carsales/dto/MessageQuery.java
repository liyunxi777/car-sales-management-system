package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 站内消息分页查询入参（FR-11.5）。
 */
@Getter
@Setter
public class MessageQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 事件类型（EventType 编码，可选） */
    private String eventType;

    /** 是否已读：1 已读、0 未读（可选） */
    private Integer isRead;
}

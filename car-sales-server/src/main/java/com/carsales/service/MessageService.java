package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.MessageQuery;
import com.carsales.vo.MessageVO;

/**
 * 站内消息服务（FR-11.5 / FR-11.6）。
 */
public interface MessageService {

    /** 分页查询本人消息（按推送时间倒序） */
    PageResult<MessageVO> pageQuery(MessageQuery query);

    /** 本人未读数 */
    Long unreadCount();

    /** 标记单条已读（仅本人消息） */
    void markRead(Long id);

    /** 全部标为已读 */
    void markAllRead();
}

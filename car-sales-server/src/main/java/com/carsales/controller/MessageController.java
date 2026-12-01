package com.carsales.controller;

import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.MessageQuery;
import com.carsales.service.MessageService;
import com.carsales.vo.MessageVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 站内消息接口（需求 5.11，FR-11.5 / FR-11.6）。
 *
 * <p>历史消息一律走本 REST 接口，WebSocket 只负责实时推送（CLAUDE.md 2.3）。
 * 前端封装：{@code car-sales-web/src/api/message.js}。</p>
 */
@Validated
@RestController
@RequestMapping("/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** 分页查询本人消息（按推送时间倒序） */
    @GetMapping
    public Result<PageResult<MessageVO>> page(@Valid MessageQuery query) {
        return Result.success(messageService.pageQuery(query));
    }

    /** 本人未读数（顶部角标） */
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.success(messageService.unreadCount());
    }

    /** 标记单条已读 */
    @PatchMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        messageService.markRead(id);
        return Result.success(null);
    }

    /** 全部标为已读 */
    @PatchMapping("/read-all")
    public Result<Void> markAllRead() {
        messageService.markAllRead();
        return Result.success(null);
    }
}

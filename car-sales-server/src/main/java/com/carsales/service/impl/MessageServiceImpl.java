package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.MessageQuery;
import com.carsales.entity.Message;
import com.carsales.mapper.MessageMapper;
import com.carsales.service.MessageService;
import com.carsales.vo.MessageVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 站内消息服务实现（FR-11.5 / FR-11.6）。
 *
 * <p>消息中心数据走 REST（CLAUDE.md 2.3）：历史消息一律查库，WebSocket 只负责实时触达。
 * 仅可操作 receiver_id 为当前登录人的消息，越权按 403 处理。</p>
 */
@Slf4j
@Service
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements MessageService {

    @Override
    public PageResult<MessageVO> pageQuery(MessageQuery query) {
        Long receiverId = UserContext.requireUserId();
        IPage<MessageVO> page = baseMapper.selectMessagePage(
                Page.of(query.getPageNum(), query.getPageSize()), query, receiverId);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    public Long unreadCount() {
        Long receiverId = UserContext.requireUserId();
        Long count = baseMapper.selectUnreadCount(receiverId);
        return count == null ? 0L : count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long id) {
        Long receiverId = UserContext.requireUserId();
        Message message = this.getById(id);
        if (message == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND);
        }
        if (!message.getReceiverId().equals(receiverId)) {
            throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
        }
        if (message.getIsRead() != null && message.getIsRead() == 1) {
            return;
        }
        message.setIsRead(1);
        message.setReadTime(LocalDateTime.now());
        this.updateById(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead() {
        Long receiverId = UserContext.requireUserId();
        this.update(new LambdaUpdateWrapper<Message>()
                .eq(Message::getReceiverId, receiverId)
                .eq(Message::getIsRead, 0)
                .set(Message::getIsRead, 1)
                .set(Message::getReadTime, LocalDateTime.now()));
    }
}

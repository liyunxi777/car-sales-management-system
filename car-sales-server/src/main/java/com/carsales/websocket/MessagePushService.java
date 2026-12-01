package com.carsales.websocket;

import com.carsales.common.enums.BizType;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.EventType;
import com.carsales.common.enums.Role;
import com.carsales.entity.Employee;
import com.carsales.entity.Message;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.mapper.MessageMapper;
import com.carsales.vo.MessageVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 站内消息推送服务（CLAUDE.md 3.7，FR-11.4 / FR-11.7）。
 *
 * <p>业务侧在关键事件处调用 {@link #push} / {@link #pushToMany}：
 * <ol>
 *   <li><b>先落库</b>（t_message）—— 落库才是送达凭据，离线用户靠查询消息表补偿；</li>
 *   <li><b>再推送</b>（在线会话实时触达），推送失败隔离（try-catch + warn），
 *       绝不抛异常穿透到业务事务，不影响订单/审核/收款等主流程（FR-11.7）。</li>
 * </ol></p>
 *
 * <p>调用方需在<b>业务事务提交后</b>触发，避免业务回滚后发出"幽灵消息"。</p>
 */
@Slf4j
@Component
public class MessagePushService {

    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MessageMapper messageMapper;
    private final EmployeeMapper employeeMapper;
    private final MessageWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;

    public MessagePushService(MessageMapper messageMapper,
                              EmployeeMapper employeeMapper,
                              MessageWebSocketHandler webSocketHandler,
                              ObjectMapper objectMapper) {
        this.messageMapper = messageMapper;
        this.employeeMapper = employeeMapper;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
    }

    /**
     * 推送消息给单个接收人。
     */
    public void push(Long receiverId, EventType eventType, String title, String content,
                     BizType bizType, Long bizId) {
        if (receiverId == null) {
            return;
        }
        Message message = save(receiverId, eventType, title, content, bizType, bizId);
        send(message);
    }

    /**
     * 推送消息给多个接收人（自动去重）。
     */
    public void pushToMany(List<Long> receiverIds, EventType eventType, String title, String content,
                           BizType bizType, Long bizId) {
        if (receiverIds == null || receiverIds.isEmpty()) {
            return;
        }
        // 去重：同一接收人只落库/推送一次
        for (Long receiverId : new LinkedHashSet<>(receiverIds)) {
            if (receiverId == null) {
                continue;
            }
            Message message = save(receiverId, eventType, title, content, bizType, bizId);
            send(message);
        }
    }

    /**
     * 推送给某角色的所有在职员工（如「订单待审核」推给全部管理员、「库存预警」推给管理员+库存管理员）。
     */
    public void pushToRole(Role role, EventType eventType, String title, String content,
                           BizType bizType, Long bizId) {
        if (role == null) {
            return;
        }
        List<Long> receiverIds = employeeMapper.selectList(new LambdaQueryWrapper<Employee>()
                        .eq(Employee::getRole, role)
                        .eq(Employee::getStatus, EmployeeStatus.ON_JOB))
                .stream()
                .map(Employee::getId)
                .collect(Collectors.toList());
        pushToMany(receiverIds, eventType, title, content, bizType, bizId);
    }

    /**
     * 在业务事务提交后执行任务（CLAUDE.md 3.7：推送须在事务提交后触发，避免回滚后发幽灵消息）。
     *
     * <p>无活动事务时直接执行。任务内的推送异常已被 {@link #send} 隔离，不会影响主流程。</p>
     */
    public void runAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    /** 落库，返回落库后的消息（含自增 ID） */
    private Message save(Long receiverId, EventType eventType, String title, String content,
                         BizType bizType, Long bizId) {
        Message message = new Message();
        message.setReceiverId(receiverId);
        message.setEventType(eventType == null ? null : eventType.getCode());
        message.setTitle(title);
        message.setContent(content);
        message.setBizType(bizType == null ? null : bizType.getCode());
        message.setBizId(bizId);
        message.setIsRead(0);
        message.setPushTime(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }

    /** 推送（隔离失败，不影响业务） */
    private void send(Message message) {
        try {
            String json = objectMapper.writeValueAsString(toVO(message));
            webSocketHandler.sendToUser(message.getReceiverId(), json);
        } catch (Exception e) {
            log.warn("消息推送失败（已隔离）：receiverId={}, eventType={}",
                    message.getReceiverId(), message.getEventType(), e);
        }
    }

    /** 落库消息转 VO（推送 JSON 与 MessageVO 结构一致，CLAUDE.md 2.7.1） */
    private MessageVO toVO(Message message) {
        MessageVO vo = new MessageVO();
        vo.setMessageId(message.getId() == null ? null : String.valueOf(message.getId()));
        vo.setEventType(message.getEventType());
        vo.setTitle(message.getTitle());
        vo.setContent(message.getContent());
        vo.setBizType(message.getBizType());
        vo.setBizId(message.getBizId() == null ? null : String.valueOf(message.getBizId()));
        vo.setIsRead(0);
        vo.setPushTime(message.getPushTime() == null ? null : message.getPushTime().format(DATETIME_FORMATTER));
        return vo;
    }
}

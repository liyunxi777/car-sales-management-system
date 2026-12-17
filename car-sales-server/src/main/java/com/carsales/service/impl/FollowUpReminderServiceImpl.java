package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carsales.common.enums.BizType;
import com.carsales.common.enums.CustomerStatus;
import com.carsales.common.enums.EventType;
import com.carsales.entity.Customer;
import com.carsales.mapper.CustomerMapper;
import com.carsales.mapper.MessageMapper;
import com.carsales.service.FollowUpReminderService;
import com.carsales.websocket.MessagePushService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 跟进到期提醒实现（FR-3.6 / FR-11.4）。
 *
 * <p>扫描 {@code t_customer} 中状态为「跟进中」且 {@code next_follow_time <= 当前时间} 的客户，
 * 向客户所属销售顾问推送一条 {@code FOLLOW_UP_DUE} 站内消息（关联 {@code CUSTOMER}/{@code 客户ID}）。
 * 消息走 {@link MessagePushService#push}：先落库后推送，推送失败隔离不影响扫描。</p>
 *
 * <p>去重规则：同一客户在当前 {@code next_follow_time} 到期后只提醒一次
 * （按 t_message 中 {@code push_time >= next_follow_time} 的 FOLLOW_UP_DUE 记录判断）；
 * 登记新跟进并改写 next_follow_time 后，新到期时间晚于历史推送，会重新触发提醒。</p>
 */
@Slf4j
@Service
public class FollowUpReminderServiceImpl implements FollowUpReminderService {

    private static final DateTimeFormatter FOLLOW_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CustomerMapper customerMapper;
    private final MessageMapper messageMapper;
    private final MessagePushService messagePushService;

    public FollowUpReminderServiceImpl(CustomerMapper customerMapper,
                                       MessageMapper messageMapper,
                                       MessagePushService messagePushService) {
        this.customerMapper = customerMapper;
        this.messageMapper = messageMapper;
        this.messagePushService = messagePushService;
    }

    /** 定时入口：cron 可在 app.follow-up.remind-cron 覆盖（默认每 10 分钟） */
    @Scheduled(cron = "${app.follow-up.remind-cron:0 */10 * * * ?}")
    public void scheduledRemind() {
        remindDueCustomers();
    }

    @Override
    public int remindDueCustomers() {
        LocalDateTime now = LocalDateTime.now();
        List<Customer> dueCustomers = customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getStatus, CustomerStatus.FOLLOWING)
                .isNotNull(Customer::getNextFollowTime)
                .le(Customer::getNextFollowTime, now)
                .orderByAsc(Customer::getNextFollowTime)
                .orderByAsc(Customer::getId));

        int pushed = 0;
        for (Customer customer : dueCustomers) {
            try {
                if (customer.getSalesId() == null) {
                    continue;
                }
                if (alreadyReminded(customer)) {
                    continue;
                }
                messagePushService.push(customer.getSalesId(), EventType.FOLLOW_UP_DUE,
                        "跟进到期提醒", buildContent(customer),
                        BizType.CUSTOMER, customer.getId());
                pushed++;
            } catch (Exception e) {
                // 单条失败不影响其余客户：消息落库/推送异常不得中断整批扫描（FR-11.7）
                log.warn("跟进到期提醒处理失败：customerId={}", customer.getId(), e);
            }
        }
        if (pushed > 0) {
            log.info("跟进到期提醒已推送 {} 条（本次扫描到 {} 位到期客户）", pushed, dueCustomers.size());
        }
        return pushed;
    }

    private boolean alreadyReminded(Customer customer) {
        Long count = messageMapper.countFollowUpDue(
                customer.getId(), customer.getNextFollowTime(),
                EventType.FOLLOW_UP_DUE.getCode(), BizType.CUSTOMER.getCode());
        return count != null && count > 0;
    }

    private String buildContent(Customer customer) {
        return String.format("客户「%s」的下次跟进时间 %s 已到期，请及时跟进。",
                customer.getName(), customer.getNextFollowTime().format(FOLLOW_TIME_FORMATTER));
    }
}

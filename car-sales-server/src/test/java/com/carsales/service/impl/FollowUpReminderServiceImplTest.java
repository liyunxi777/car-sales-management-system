package com.carsales.service.impl;

import com.carsales.common.enums.BizType;
import com.carsales.common.enums.CustomerStatus;
import com.carsales.common.enums.EventType;
import com.carsales.entity.Customer;
import com.carsales.mapper.CustomerMapper;
import com.carsales.mapper.MessageMapper;
import com.carsales.websocket.MessagePushService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 跟进到期提醒测试（FR-3.6 / FR-11.4）。
 *
 * <p>覆盖：到期客户向所属销售顾问推送 FOLLOW_UP_DUE 且内容含姓名与跟进时间、
 * 同一到期时间已提醒过则跳过（去重）、无归属销售跳过、单条异常不中断其余客户。</p>
 */
@ExtendWith(MockitoExtension.class)
class FollowUpReminderServiceImplTest {

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private MessageMapper messageMapper;

    @Mock
    private MessagePushService messagePushService;

    private FollowUpReminderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FollowUpReminderServiceImpl(customerMapper, messageMapper, messagePushService);
    }

    private Customer customer(Long id, String name, Long salesId, LocalDateTime dueTime) {
        Customer c = new Customer();
        c.setId(id);
        c.setName(name);
        c.setSalesId(salesId);
        c.setStatus(CustomerStatus.FOLLOWING);
        c.setNextFollowTime(dueTime);
        return c;
    }

    @Test
    @DisplayName("到期客户向所属销售顾问推送 FOLLOW_UP_DUE，内容含姓名与跟进时间")
    void pushesDueCustomerToOwner() {
        Customer due = customer(1L, "张三", 10L, LocalDateTime.of(2026, 12, 16, 9, 30));
        when(customerMapper.selectList(any())).thenReturn(List.of(due));
        when(messageMapper.countFollowUpDue(eq(1L), eq(due.getNextFollowTime()),
                eq(EventType.FOLLOW_UP_DUE.getCode()), eq(BizType.CUSTOMER.getCode()))).thenReturn(0L);

        int count = service.remindDueCustomers();

        assertEquals(1, count);
        verify(messagePushService).push(eq(10L), eq(EventType.FOLLOW_UP_DUE), eq("跟进到期提醒"),
                contains("张三"), eq(BizType.CUSTOMER), eq(1L));
        verify(messagePushService).push(eq(10L), eq(EventType.FOLLOW_UP_DUE), eq("跟进到期提醒"),
                contains("2026-12-16 09:30"), eq(BizType.CUSTOMER), eq(1L));
    }

    @Test
    @DisplayName("同一到期时间已提醒过的客户不重复推送")
    void skipsAlreadyReminded() {
        Customer due = customer(2L, "李四", 11L, LocalDateTime.of(2026, 12, 16, 10, 0));
        when(customerMapper.selectList(any())).thenReturn(List.of(due));
        when(messageMapper.countFollowUpDue(eq(2L), any(), any(), any())).thenReturn(1L);

        int count = service.remindDueCustomers();

        assertEquals(0, count);
        verify(messagePushService, never()).push(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("客户无归属销售顾问时跳过")
    void skipsCustomerWithoutSales() {
        Customer due = customer(3L, "王五", null, LocalDateTime.of(2026, 12, 16, 10, 0));
        when(customerMapper.selectList(any())).thenReturn(List.of(due));

        int count = service.remindDueCustomers();

        assertEquals(0, count);
        verify(messageMapper, never()).countFollowUpDue(any(), any(), any(), any());
        verify(messagePushService, never()).push(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("单条推送异常不影响其余客户，返回成功条数")
    void continuesWhenOnePushFails() {
        Customer first = customer(4L, "赵六", 12L, LocalDateTime.of(2026, 12, 16, 8, 0));
        Customer second = customer(5L, "钱七", 13L, LocalDateTime.of(2026, 12, 16, 9, 0));
        when(customerMapper.selectList(any())).thenReturn(List.of(first, second));
        when(messageMapper.countFollowUpDue(any(), any(), any(), any())).thenReturn(0L);
        doThrow(new RuntimeException("db down")).when(messagePushService)
                .push(eq(12L), any(), any(), any(), any(), any());

        int count = service.remindDueCustomers();

        assertEquals(1, count);
        verify(messagePushService, times(1)).push(eq(13L), eq(EventType.FOLLOW_UP_DUE),
                eq("跟进到期提醒"), contains("钱七"), eq(BizType.CUSTOMER), eq(5L));
    }

    @Test
    @DisplayName("没有到期客户时不查询消息表、不推送")
    void noDueCustomers() {
        when(customerMapper.selectList(any())).thenReturn(List.of());

        int count = service.remindDueCustomers();

        assertEquals(0, count);
        verify(messageMapper, never()).countFollowUpDue(any(), any(), any(), any());
        verify(messagePushService, never()).push(any(), any(), any(), any(), any(), any());
    }
}

package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.MessageQuery;
import com.carsales.entity.Message;
import com.carsales.vo.MessageVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 站内消息 Mapper。
 */
public interface MessageMapper extends BaseMapper<Message> {

    /** 分页查询本人消息（按推送时间倒序） */
    IPage<MessageVO> selectMessagePage(Page<?> page, @Param("q") MessageQuery query,
                                       @Param("receiverId") Long receiverId);

    /** 本人未读数 */
    Long selectUnreadCount(@Param("receiverId") Long receiverId);

    /**
     * 统计某客户在当前下次跟进时间之后是否已发过到期提醒（FOLLOW_UP_DUE）。
     *
     * <p>用于定时任务去重：同一客户的同一次「下次跟进时间」只提醒一次；
     * 销售顾问登记新跟进并更新 next_follow_time 后，到期时间晚于历史推送，
     * 会再次触发提醒。</p>
     *
     * @param customerId 客户ID（biz_id）
     * @param dueTime    当前下次跟进时间（提醒须发生在到期之后）
     * @param eventType  事件类型编码（取 EventType.FOLLOW_UP_DUE.getCode()）
     * @param bizType    业务类型编码（取 BizType.CUSTOMER.getCode()）
     */
    Long countFollowUpDue(@Param("customerId") Long customerId,
                          @Param("dueTime") LocalDateTime dueTime,
                          @Param("eventType") String eventType,
                          @Param("bizType") String bizType);
}

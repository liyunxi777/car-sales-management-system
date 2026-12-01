package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.MessageQuery;
import com.carsales.entity.Message;
import com.carsales.vo.MessageVO;
import org.apache.ibatis.annotations.Param;

/**
 * 站内消息 Mapper。
 */
public interface MessageMapper extends BaseMapper<Message> {

    /** 分页查询本人消息（按推送时间倒序） */
    IPage<MessageVO> selectMessagePage(Page<?> page, @Param("q") MessageQuery query,
                                       @Param("receiverId") Long receiverId);

    /** 本人未读数 */
    Long selectUnreadCount(@Param("receiverId") Long receiverId);
}

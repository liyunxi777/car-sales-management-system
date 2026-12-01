package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carsales.entity.OrderLog;
import com.carsales.vo.OrderLogVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单流转日志 Mapper。
 */
public interface OrderLogMapper extends BaseMapper<OrderLog> {

    /** 某订单的流转日志（带操作人姓名，按时间正序） */
    List<OrderLogVO> selectByOrder(@Param("orderId") Long orderId);
}

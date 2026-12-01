package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.RevisitTaskQuery;
import com.carsales.entity.RevisitTask;
import com.carsales.vo.RevisitTaskVO;
import org.apache.ibatis.annotations.Param;

/**
 * 回访任务 Mapper。
 */
public interface RevisitTaskMapper extends BaseMapper<RevisitTask> {

    /** 分页查询回访任务（关联订单/客户/车辆），见 XML */
    IPage<RevisitTaskVO> selectTaskPage(Page<?> page, @Param("q") RevisitTaskQuery query);

    /** 回访任务详情 */
    RevisitTaskVO selectTaskDetail(@Param("id") Long id);
}

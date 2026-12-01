package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.RevisitRecordQuery;
import com.carsales.entity.RevisitRecord;
import com.carsales.vo.RevisitRecordVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 回访记录 Mapper。
 */
public interface RevisitRecordMapper extends BaseMapper<RevisitRecord> {

    /** 分页查询回访记录（关联订单/客户/回访人），见 XML */
    IPage<RevisitRecordVO> selectRecordPage(Page<?> page, @Param("q") RevisitRecordQuery query);

    /** 某回访任务下的全部回访记录 */
    List<RevisitRecordVO> selectByTask(@Param("taskId") Long taskId);
}

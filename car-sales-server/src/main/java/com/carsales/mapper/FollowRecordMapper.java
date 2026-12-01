package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.FollowRecordQuery;
import com.carsales.entity.FollowRecord;
import com.carsales.vo.FollowRecordVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 客户跟进记录 Mapper。带跟进人姓名的查询走 XML。
 */
public interface FollowRecordMapper extends BaseMapper<FollowRecord> {

    /**
     * 查询某客户的跟进记录（LEFT JOIN 员工带出跟进人姓名），按时间倒序。
     *
     * @param customerId 客户 ID
     * @return 跟进记录 VO 列表，无数据返回空集合
     */
    List<FollowRecordVO> selectByCustomer(@Param("customerId") Long customerId);

    /**
     * 分页查询跟进记录（跨客户，LEFT JOIN 客户/员工带出客户姓名、电话与跟进人姓名）。
     */
    IPage<FollowRecordVO> selectFollowPage(Page<?> page, @Param("q") FollowRecordQuery query);
}

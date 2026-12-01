package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.RevisitRecordForm;
import com.carsales.dto.RevisitRecordQuery;
import com.carsales.dto.RevisitTaskQuery;
import com.carsales.entity.SalesOrder;
import com.carsales.vo.RevisitRecordVO;
import com.carsales.vo.RevisitTaskVO;

/**
 * 售后回访服务（FR-7.1 ~ FR-7.5）。契约见 docs/api/09-售后回访-接口契约.md。
 */
public interface RevisitService {

    /** 分页查询回访任务（SALES 服务端强制本人） */
    PageResult<RevisitTaskVO> pageTasks(RevisitTaskQuery query);

    /** 回访任务详情（含回访记录列表） */
    RevisitTaskVO getTaskDetail(Long id);

    /** 分页查询回访记录（SALES 服务端强制本人） */
    PageResult<RevisitRecordVO> pageRecords(RevisitRecordQuery query);

    /** 登记回访（关联订单，可关联任务） */
    RevisitRecordVO addRecord(RevisitRecordForm form);

    /** 关闭回访任务（已回访待关闭 → 已关闭） */
    void closeTask(Long id);

    /**
     * 交车登记后自动生成待回访任务（FR-7.3）。
     *
     * <p>由 {@code SalesOrderServiceImpl.delivery} 在同一事务内调用；
     * 幂等：订单已存在任务时跳过。</p>
     */
    void createTaskForDelivery(SalesOrder order);
}

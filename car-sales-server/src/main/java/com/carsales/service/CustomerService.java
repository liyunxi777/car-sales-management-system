package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.CustomerAssignForm;
import com.carsales.dto.CustomerForm;
import com.carsales.dto.CustomerQuery;
import com.carsales.dto.FollowRecordForm;
import com.carsales.dto.FollowRecordQuery;
import com.carsales.vo.CustomerVO;
import com.carsales.vo.FollowRecordVO;

import java.util.List;

/**
 * 客户与跟进服务（需求 5.3，FR-3.1 ~ FR-3.8）。
 *
 * <p>契约见 {@code docs/api/06-客户管理-接口契约.md}。</p>
 */
public interface CustomerService {

    /** 跟进到期筛选：今日待跟进（[今日 00:00:00, 明日 00:00:00)） */
    String FOLLOW_DUE_TODAY = "TODAY";

    /** 跟进到期筛选：已逾期（< 今日 00:00:00） */
    String FOLLOW_DUE_OVERDUE = "OVERDUE";

    /** 分页查询客户（SALES 服务端强制本人） */
    PageResult<CustomerVO> pageQuery(CustomerQuery query);

    /** 客户详情（含跟进记录） */
    CustomerVO getDetail(Long id);

    /** 新增客户（FR-3.3：SALES 默认归属本人，ADMIN 可分配） */
    CustomerVO create(CustomerForm form);

    /** 编辑客户（不更新归属与状态） */
    CustomerVO update(Long id, CustomerForm form);

    /** 删除客户（已关联订单禁删） */
    void delete(Long id);

    /** 转移归属（仅 ADMIN，FR-3.4） */
    CustomerVO assign(Long id, CustomerAssignForm form);

    /** 跟进记录列表（按时间倒序） */
    List<FollowRecordVO> listFollowUps(Long customerId);

    /** 跟进记录总览分页（跨客户，SALES 强制本人） */
    PageResult<FollowRecordVO> pageFollowUps(FollowRecordQuery query);

    /** 新增跟进记录（回写客户 next_follow_time，FR-3.6） */
    FollowRecordVO addFollowUp(Long customerId, FollowRecordForm form);

    /** 客户成交（订单收款确认时调用，FR-3.7 / FR-5.6：状态置「已成交」） */
    void markDealt(Long customerId);
}

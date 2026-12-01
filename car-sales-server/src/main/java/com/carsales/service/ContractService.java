package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.ContractForm;
import com.carsales.dto.ContractQuery;
import com.carsales.vo.ContractVO;

/**
 * 合同服务（FR-6.1 ~ FR-6.5）。契约见 docs/api/08-合同管理-接口契约.md。
 */
public interface ContractService {

    /** 分页查询合同（SALES 服务端强制本人） */
    PageResult<ContractVO> pageQuery(ContractQuery query);

    /** 合同详情 */
    ContractVO getDetail(Long id);

    /** 创建合同（仅已审核/已完成订单） */
    ContractVO create(ContractForm form);

    /** 编辑合同（未交车可编辑；已交车仅 ADMIN） */
    ContractVO update(Long id, ContractForm form);

    /** 删除合同（仅 ADMIN；已交车禁删，逻辑删除） */
    void delete(Long id);

    /** 订单是否已登记有效合同（订单取消前校验，FR-6.x / 4008） */
    boolean existsContract(Long orderId);
}

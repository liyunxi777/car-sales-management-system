package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.ContractQuery;
import com.carsales.entity.Contract;
import com.carsales.vo.ContractVO;
import org.apache.ibatis.annotations.Param;

/**
 * 合同 Mapper。分页/详情带订单、客户、车辆名，走 XML 复杂查询。
 */
public interface ContractMapper extends BaseMapper<Contract> {

    /** 分页查询合同 */
    IPage<ContractVO> selectContractPage(Page<?> page, @Param("q") ContractQuery q);

    /** 合同详情 */
    ContractVO selectContractDetail(@Param("id") Long id);

    /** 查询指定前缀下最大的合同编号 */
    String selectMaxContractNo(@Param("prefix") String prefix);

    /** 订单已登记的有效合同数（取消订单前校验 4008） */
    Long countByOrder(@Param("orderId") Long orderId);
}

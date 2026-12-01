package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.ContractStatus;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.ContractForm;
import com.carsales.dto.ContractQuery;
import com.carsales.entity.Contract;
import com.carsales.mapper.ContractMapper;
import com.carsales.service.ContractService;
import com.carsales.service.SalesOrderService;
import com.carsales.vo.ContractVO;
import com.carsales.vo.SalesOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 合同服务实现（FR-6.1 ~ FR-6.5）。
 *
 * <p>合同仅关联「已审核」「已完成」订单；交车后合同锁定（仅 ADMIN 可改、禁删）；
 * 删除仅 ADMIN 且逻辑删除留痕（CLAUDE.md 3.6）。跨模块读订单走
 * {@link SalesOrderService}（不注入订单 Mapper，CLAUDE.md 2.1）。</p>
 */
@Slf4j
@Service
public class ContractServiceImpl extends ServiceImpl<ContractMapper, Contract>
        implements ContractService {

    private final SalesOrderService salesOrderService;

    public ContractServiceImpl(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @Override
    public PageResult<ContractVO> pageQuery(ContractQuery query) {
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }
        IPage<ContractVO> page = baseMapper.selectContractPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::enrichContract);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    public ContractVO getDetail(Long id) {
        Contract contract = requireContract(id);
        checkViewPermission(contract);
        ContractVO vo = baseMapper.selectContractDetail(id);
        enrichContract(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ContractVO create(ContractForm form) {
        LoginUser user = UserContext.require();
        SalesOrderVO order = requireOrder(form.getOrderId());
        // 仅已审核/已完成订单可登记合同（FR-6.1）
        if (order.getStatus() != OrderStatus.AUDITED.getCode()
                && order.getStatus() != OrderStatus.COMPLETED.getCode()) {
            throw new BizException(ResultCode.CONTRACT_STATUS_NOT_ALLOWED);
        }
        // 一条订单最多一份有效合同
        if (existsContract(order.getId())) {
            throw new BizException(ResultCode.DATA_EXISTS, "该订单已登记合同");
        }
        checkOrderOwner(user, order);

        Contract contract = new Contract();
        contract.setContractNo(resolveContractNo(form.getContractNo(), null));
        contract.setOrderId(order.getId());
        contract.setCustomerId(order.getCustomerId());
        contract.setVehicleId(order.getVehicleId());
        contract.setDealPrice(form.getDealPrice() == null ? order.getDealPrice() : form.getDealPrice());
        contract.setDepositAmount(form.getDepositAmount() == null ? order.getDepositAmount() : form.getDepositAmount());
        contract.setSignDate(form.getSignDate());
        contract.setDeliveryDate(form.getDeliveryDate());
        contract.setStatus(resolveStatus(form.getStatus()));
        contract.setRemark(form.getRemark());
        this.save(contract);

        log.info("登记合同：contractId={}, contractNo={}, orderId={}, 操作人={}",
                contract.getId(), contract.getContractNo(), order.getId(), user.getId());
        return getDetail(contract.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ContractVO update(Long id, ContractForm form) {
        LoginUser user = UserContext.require();
        Contract contract = requireContract(id);
        SalesOrderVO order = requireOrder(contract.getOrderId());

        // 交车后合同锁定：仅 ADMIN 可改（FR-6.5）
        if (order.getDelivered() != null && order.getDelivered() == 1) {
            if (!user.isAdmin()) {
                throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
            }
        } else {
            checkOrderOwner(user, order);
        }

        contract.setContractNo(resolveContractNo(form.getContractNo(), id));
        contract.setDealPrice(form.getDealPrice() == null ? order.getDealPrice() : form.getDealPrice());
        contract.setDepositAmount(form.getDepositAmount() == null ? order.getDepositAmount() : form.getDepositAmount());
        contract.setSignDate(form.getSignDate());
        contract.setDeliveryDate(form.getDeliveryDate());
        contract.setStatus(resolveStatus(form.getStatus()));
        contract.setRemark(form.getRemark());
        this.updateById(contract);

        log.info("修改合同：contractId={}, 操作人={}", id, user.getId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LoginUser user = UserContext.require();
        if (!user.isAdmin()) {
            throw new ForbiddenException(ResultCode.ROLE_NOT_ALLOWED);
        }
        Contract contract = requireContract(id);
        SalesOrderVO order = requireOrder(contract.getOrderId());
        // 已交车合同禁删（FR-6.5）
        if (order.getDelivered() != null && order.getDelivered() == 1) {
            throw new BizException(ResultCode.CONTRACT_STATUS_INVALID, "已交车订单的合同不允许删除");
        }
        this.removeById(id);
        log.info("删除合同（逻辑删除）：contractId={}, 操作人={}", id, user.getId());
    }

    @Override
    public boolean existsContract(Long orderId) {
        Long count = baseMapper.countByOrder(orderId);
        return count != null && count > 0;
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private static final DateTimeFormatter CONTRACT_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private Contract requireContract(Long id) {
        Contract contract = this.getById(id);
        if (contract == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "合同不存在或已被删除");
        }
        return contract;
    }

    /** 读订单（不存在抛 4009；SALES 非本人由 getDetail 抛 403） */
    private SalesOrderVO requireOrder(Long id) {
        return salesOrderService.getDetail(id);
    }

    /** 查看权限：ADMIN/FINANCE 全部，SALES 本人订单 */
    private void checkViewPermission(Contract contract) {
        LoginUser user = UserContext.require();
        if (user.isAdmin() || user.getRole() == Role.FINANCE) {
            return;
        }
        if (user.getRole() == Role.SALES) {
            SalesOrderVO order = requireOrder(contract.getOrderId());
            if (order.getSalesId().equals(user.getId())) {
                return;
            }
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 订单归属校验（SALES 仅本人订单 / ADMIN） */
    private void checkOrderOwner(LoginUser user, SalesOrderVO order) {
        if (user.isAdmin()) {
            return;
        }
        if (user.getRole() == Role.SALES && order.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 合同编号解析：手工录入校验唯一；空则自动生成 HT+日期+流水 */
    private String resolveContractNo(String contractNo, Long excludeId) {
        if (StringUtils.hasText(contractNo)) {
            String no = contractNo.trim();
            ensureContractNoAvailable(no, excludeId);
            return no;
        }
        String prefix = "HT" + LocalDate.now().format(CONTRACT_NO_DATE);
        String maxNo = baseMapper.selectMaxContractNo(prefix);
        int seq = 1;
        if (maxNo != null && maxNo.length() > prefix.length()) {
            try {
                seq = Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            } catch (NumberFormatException ignored) {
                // 异常数据忽略，从 1 开始
            }
        }
        return prefix + String.format("%04d", seq);
    }

    private void ensureContractNoAvailable(String contractNo, Long excludeId) {
        Long count = baseMapper.selectCount(new LambdaQueryWrapper<Contract>()
                .eq(Contract::getContractNo, contractNo)
                .ne(excludeId != null, Contract::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.CONTRACT_NO_DUPLICATED);
        }
    }

    /** 合同状态解析：空默认待签，非法抛参数错误 */
    private ContractStatus resolveStatus(Integer status) {
        if (status == null) {
            return ContractStatus.UNSIGNED;
        }
        ContractStatus result = ContractStatus.ofNullable(status);
        if (result == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的合同状态");
        }
        return result;
    }

    /** 合同 VO 状态译码 */
    private void enrichContract(ContractVO vo) {
        if (vo == null) {
            return;
        }
        ContractStatus status = ContractStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
    }
}

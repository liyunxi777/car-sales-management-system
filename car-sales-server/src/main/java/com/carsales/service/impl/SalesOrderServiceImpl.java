package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.OrderAction;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.enums.BizType;
import com.carsales.common.enums.EventType;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.OrderAuditForm;
import com.carsales.dto.OrderCancelForm;
import com.carsales.dto.OrderDeliveryForm;
import com.carsales.dto.OrderForm;
import com.carsales.dto.OrderQuery;
import com.carsales.entity.OrderLog;
import com.carsales.entity.SalesOrder;
import com.carsales.mapper.OrderLogMapper;
import com.carsales.mapper.SalesOrderMapper;
import com.carsales.service.ContractService;
import com.carsales.service.CustomerService;
import com.carsales.service.RevisitService;
import com.carsales.service.SalesOrderService;
import com.carsales.service.VehicleService;
import com.carsales.websocket.MessagePushService;
import com.carsales.vo.CustomerVO;
import com.carsales.vo.OrderLogVO;
import com.carsales.vo.SalesOrderVO;
import com.carsales.vo.VehicleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 销售订单服务实现（FR-5.1 ~ FR-5.9）。
 *
 * <p>状态机（CLAUDE.md 3.1）与防一车多卖（CLAUDE.md 3.2）是 P0 红线，集中在本类实现。
 * 跨模块：车辆占用/释放/售出走 {@link VehicleService}，客户成交走 {@link CustomerService}，
 * 合同存在性校验走 {@link ContractService}，不直接注入他模块 Mapper（CLAUDE.md 2.1）。</p>
 */
@Slf4j
@Service
public class SalesOrderServiceImpl extends ServiceImpl<SalesOrderMapper, SalesOrder>
        implements SalesOrderService {

    private final OrderLogMapper orderLogMapper;
    private final VehicleService vehicleService;
    private final CustomerService customerService;
    private final ContractService contractService;
    private final RevisitService revisitService;
    private final MessagePushService messagePushService;

    public SalesOrderServiceImpl(OrderLogMapper orderLogMapper,
                                 VehicleService vehicleService,
                                 CustomerService customerService,
                                 @Lazy ContractService contractService,
                                 @Lazy RevisitService revisitService,
                                 MessagePushService messagePushService) {
        this.orderLogMapper = orderLogMapper;
        this.vehicleService = vehicleService;
        this.customerService = customerService;
        this.contractService = contractService;
        this.revisitService = revisitService;
        this.messagePushService = messagePushService;
    }

    @Override
    public PageResult<SalesOrderVO> pageQuery(OrderQuery query) {
        LoginUser user = UserContext.require();
        // SALES 数据范围：仅本人订单（FR-5.2）
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }
        IPage<SalesOrderVO> page = baseMapper.selectOrderPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::enrichOrder);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    public SalesOrderVO getDetail(Long id) {
        SalesOrder order = requireOrder(id);
        checkViewPermission(order);
        SalesOrderVO vo = baseMapper.selectOrderDetail(id);
        enrichOrder(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO create(OrderForm form) {
        LoginUser user = UserContext.require();
        // 归属：订单创建人 = 当前销售顾问本人
        Long salesId = user.getId();
        requireOwnedCustomer(form.getCustomerId());
        requireInStockVehicle(form.getVehicleId());

        SalesOrder order = new SalesOrder();
        order.setOrderNo(generateOrderNo());
        order.setCustomerId(form.getCustomerId());
        order.setVehicleId(form.getVehicleId());
        order.setSalesId(salesId);
        order.setDealPrice(form.getDealPrice());
        order.setDepositAmount(defaultZero(form.getDepositAmount()));
        order.setDiscountAmount(defaultZero(form.getDiscountAmount()));
        order.setStatus(OrderStatus.DRAFT);
        order.setDelivered(0);
        order.setRemark(form.getRemark());
        this.save(order);

        writeLog(order.getId(), OrderAction.CREATE, null, OrderStatus.DRAFT.getCode(), null);
        log.info("创建订单草稿：orderId={}, orderNo={}, salesId={}", order.getId(), order.getOrderNo(), salesId);

        return getDetail(order.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO update(Long id, OrderForm form) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        checkOwnerPermission(order);
        // 仅草稿/已驳回可编辑（FR-5.7；待审核须先撤回）
        if (order.getStatus() != OrderStatus.DRAFT && order.getStatus() != OrderStatus.REJECTED) {
            throw new BizException(ResultCode.ORDER_NOT_EDITABLE);
        }
        requireOwnedCustomer(form.getCustomerId());
        requireInStockVehicle(form.getVehicleId());

        order.setCustomerId(form.getCustomerId());
        order.setVehicleId(form.getVehicleId());
        order.setDealPrice(form.getDealPrice());
        order.setDepositAmount(defaultZero(form.getDepositAmount()));
        order.setDiscountAmount(defaultZero(form.getDiscountAmount()));
        order.setRemark(form.getRemark());
        this.updateById(order);

        writeLog(order.getId(), OrderAction.UPDATE, order.getStatus().getCode(), order.getStatus().getCode(), null);
        log.info("修改订单：orderId={}, 操作人={}", id, user.getId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        checkOwnerPermission(order);
        if (order.getStatus() != OrderStatus.DRAFT && order.getStatus() != OrderStatus.REJECTED) {
            throw new BizException(ResultCode.ORDER_NOT_EDITABLE);
        }
        this.removeById(id);
        log.info("删除订单（逻辑删除）：orderId={}, 操作人={}", id, user.getId());
    }

    @Override
    public List<OrderLogVO> listLogs(Long orderId) {
        SalesOrder order = requireOrder(orderId);
        checkViewPermission(order);
        List<OrderLogVO> list = orderLogMapper.selectByOrder(orderId);
        list.forEach(this::enrichLog);
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO submit(Long id) {
        SalesOrder order = requireOrder(id);
        checkOwnerPermission(order);
        if (order.getStatus() != OrderStatus.DRAFT && order.getStatus() != OrderStatus.REJECTED) {
            throw new BizException(ResultCode.ORDER_STATUS_NOT_ALLOWED);
        }
        // 原子占用车辆（防一车多卖，CLAUDE.md 3.2）：失败即车辆已被其他订单占用
        if (!vehicleService.occupyVehicle(order.getVehicleId())) {
            throw new BizException(ResultCode.VEHICLE_SOLD_OR_RESERVED);
        }
        Integer before = order.getStatus().getCode();
        order.setStatus(OrderStatus.PENDING_AUDIT);
        order.setSubmitTime(LocalDateTime.now());
        this.updateById(order);

        writeLog(id, OrderAction.SUBMIT, before, OrderStatus.PENDING_AUDIT.getCode(), null);
        // 推送：订单待审核 → 全部管理员（事务提交后触发，FR-11.7）
        messagePushService.runAfterCommit(() -> messagePushService.pushToRole(
                Role.ADMIN, EventType.ORDER_PENDING_AUDIT, "订单待审核",
                "订单 " + order.getOrderNo() + " 已提交，请及时审核", BizType.SALES_ORDER, order.getId()));
        log.info("提交订单审核：orderId={}, vehicleId={}", id, order.getVehicleId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO audit(Long id, OrderAuditForm form) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        if (order.getStatus() != OrderStatus.PENDING_AUDIT) {
            throw new BizException(ResultCode.ORDER_AUDIT_NOT_ALLOWED);
        }
        Integer before = order.getStatus().getCode();

        if (Boolean.TRUE.equals(form.getPass())) {
            order.setStatus(OrderStatus.AUDITED);
            order.setAuditBy(user.getId());
            order.setAuditRemark(form.getReason());
            order.setAuditTime(LocalDateTime.now());
            this.updateById(order);
            writeLog(id, OrderAction.AUDIT_PASS, before, OrderStatus.AUDITED.getCode(), form.getReason());
            messagePushService.runAfterCommit(() -> messagePushService.push(
                    order.getSalesId(), EventType.ORDER_AUDITED, "订单审核通过",
                    "订单 " + order.getOrderNo() + " 审核通过", BizType.SALES_ORDER, order.getId()));
        } else {
            if (!StringUtils.hasText(form.getReason())) {
                throw new BizException(ResultCode.ORDER_REJECT_REASON_REQUIRED);
            }
            order.setStatus(OrderStatus.REJECTED);
            order.setAuditBy(user.getId());
            order.setAuditRemark(form.getReason());
            order.setAuditTime(LocalDateTime.now());
            this.updateById(order);
            // 驳回释放车辆（CLAUDE.md 3.1）
            vehicleService.releaseVehicle(order.getVehicleId());
            writeLog(id, OrderAction.REJECT, before, OrderStatus.REJECTED.getCode(), form.getReason());
            messagePushService.runAfterCommit(() -> messagePushService.push(
                    order.getSalesId(), EventType.ORDER_REJECTED, "订单被驳回",
                    "订单 " + order.getOrderNo() + " 被驳回：" + form.getReason(),
                    BizType.SALES_ORDER, order.getId()));
        }
        log.info("审核订单：orderId={}, pass={}, 操作人={}", id, form.getPass(), user.getId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO withdraw(Long id) {
        SalesOrder order = requireOrder(id);
        checkOwnerPermission(order);
        if (order.getStatus() != OrderStatus.PENDING_AUDIT) {
            throw new BizException(ResultCode.ORDER_STATUS_NOT_ALLOWED);
        }
        // 释放车辆
        vehicleService.releaseVehicle(order.getVehicleId());
        order.setStatus(OrderStatus.DRAFT);
        this.updateById(order);

        writeLog(id, OrderAction.WITHDRAW, OrderStatus.PENDING_AUDIT.getCode(), OrderStatus.DRAFT.getCode(), null);
        log.info("撤回订单：orderId={}", id);
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO paymentConfirm(Long id) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        if (order.getStatus() != OrderStatus.AUDITED) {
            throw new BizException(ResultCode.ORDER_PAYMENT_NOT_ALLOWED);
        }
        // 原子售出车辆（已预定→已售），失败抛业务异常
        vehicleService.markVehicleSold(order.getVehicleId());
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompleteTime(LocalDateTime.now());
        this.updateById(order);
        // 客户状态置「已成交」（FR-5.6 / CLAUDE.md 3.3 数据联动）
        customerService.markDealt(order.getCustomerId());

        writeLog(id, OrderAction.PAYMENT_CONFIRM, OrderStatus.AUDITED.getCode(),
                OrderStatus.COMPLETED.getCode(), null);
        // 推送：收款确认 → 订单创建人 + 管理员（事务提交后触发）
        messagePushService.runAfterCommit(() -> {
            String content = "订单 " + order.getOrderNo() + " 收款已确认，车辆已售";
            messagePushService.push(order.getSalesId(), EventType.PAYMENT_CONFIRMED, "收款已确认",
                    content, BizType.SALES_ORDER, order.getId());
            messagePushService.pushToRole(Role.ADMIN, EventType.PAYMENT_CONFIRMED, "收款已确认",
                    content, BizType.SALES_ORDER, order.getId());
        });
        log.info("收款确认：orderId={}, 操作人={}", id, user.getId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO cancel(Long id, OrderCancelForm form) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        OrderStatus status = order.getStatus();

        // 取消权限：草稿/待审核/已驳回 → 本人或 ADMIN；已审核 → 仅 ADMIN；已完成/已取消不可取消
        boolean cancellable;
        if (status == OrderStatus.DRAFT || status == OrderStatus.PENDING_AUDIT
                || status == OrderStatus.REJECTED) {
            cancellable = user.isAdmin() || (user.getRole() == Role.SALES
                    && order.getSalesId().equals(user.getId()));
        } else if (status == OrderStatus.AUDITED) {
            cancellable = user.isAdmin();
        } else {
            cancellable = false;
        }
        if (!cancellable) {
            throw new BizException(ResultCode.ORDER_CANCEL_NOT_ALLOWED);
        }
        // 已登记合同禁取消（CLAUDE.md 3.6）
        if (contractService.existsContract(id)) {
            throw new BizException(ResultCode.ORDER_CONTRACT_EXISTS);
        }

        Integer before = status.getCode();
        // 释放车辆：仅待审核/已审核占用车辆
        if (status == OrderStatus.PENDING_AUDIT || status == OrderStatus.AUDITED) {
            vehicleService.releaseVehicle(order.getVehicleId());
        }
        order.setStatus(OrderStatus.CANCELED);
        order.setCancelBy(user.getId());
        order.setCancelTime(LocalDateTime.now());
        order.setCancelReason(form.getReason());
        this.updateById(order);

        writeLog(id, OrderAction.CANCEL, before, OrderStatus.CANCELED.getCode(), form.getReason());
        // 推送：订单取消 → 订单创建人（事务提交后触发）
        messagePushService.runAfterCommit(() -> messagePushService.push(
                order.getSalesId(), EventType.ORDER_CANCELED, "订单已取消",
                "订单 " + order.getOrderNo() + " 已取消", BizType.SALES_ORDER, order.getId()));
        log.info("取消订单：orderId={}, 操作人={}", id, user.getId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderVO delivery(Long id, OrderDeliveryForm form) {
        LoginUser user = UserContext.require();
        SalesOrder order = requireOrder(id);
        if (order.getStatus() != OrderStatus.COMPLETED || order.getDelivered() == 1) {
            throw new BizException(ResultCode.ORDER_DELIVERY_NOT_ALLOWED);
        }
        // 交车权限：SALES 本人或 ADMIN
        if (!(user.isAdmin() || (user.getRole() == Role.SALES
                && order.getSalesId().equals(user.getId())))) {
            throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
        }
        // 交车日期不得早于完成日期（CLAUDE.md 3.3）
        LocalDate completeDate = order.getCompleteTime() == null
                ? LocalDate.now() : order.getCompleteTime().toLocalDate();
        if (form.getDeliveryDate().isBefore(completeDate)) {
            throw new BizException(ResultCode.PARAM_INVALID, "交车日期不能早于订单完成日期");
        }

        order.setDelivered(1);
        order.setDeliveryDate(form.getDeliveryDate());
        order.setDeliveryBy(user.getId());
        order.setDeliveryTime(LocalDateTime.now());
        this.updateById(order);

        writeLog(id, OrderAction.DELIVER, null, null, null);
        // 交车后生成待回访任务（FR-7.3，与交车同事务）
        revisitService.createTaskForDelivery(order);
        // 推送：交车登记 → 订单创建人（事务提交后触发）
        messagePushService.runAfterCommit(() -> messagePushService.push(
                order.getSalesId(), EventType.DELIVERY_REGISTERED, "交车已登记",
                "订单 " + order.getOrderNo() + " 已交车，请及时回访", BizType.SALES_ORDER, order.getId()));
        log.info("交车登记：orderId={}, 操作人={}", id, user.getId());
        return getDetail(id);
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private static final DateTimeFormatter ORDER_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 取订单，不存在抛 4009 */
    private SalesOrder requireOrder(Long id) {
        SalesOrder order = this.getById(id);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    /** 查看权限：ADMIN/FINANCE 全部，SALES 本人 */
    private void checkViewPermission(SalesOrder order) {
        LoginUser user = UserContext.require();
        if (user.isAdmin() || user.getRole() == Role.FINANCE) {
            return;
        }
        if (user.getRole() == Role.SALES && order.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 本人校验（SALES 仅本人订单） */
    private void checkOwnerPermission(SalesOrder order) {
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES && order.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 校验客户存在且为本人客户（FR-5.1：选择本人客户） */
    private void requireOwnedCustomer(Long customerId) {
        CustomerVO customer = customerService.getDetail(customerId); // 不存在抛 3002；非本人抛 403
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES && !customer.getSalesId().equals(user.getId())) {
            throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
        }
    }

    /** 校验车辆存在且在库（FR-5.1 / FR-5.8） */
    private void requireInStockVehicle(Long vehicleId) {
        VehicleVO vehicle = vehicleService.getDetail(vehicleId); // 不存在抛 3002
        if (vehicle.getStatus() == null || vehicle.getStatus() != VehicleStatus.IN_STOCK.getCode()) {
            throw new BizException(ResultCode.VEHICLE_NOT_IN_STOCK);
        }
    }

    /** 订单号生成：DD + yyyyMMdd + 4 位流水（CLAUDE.md 3.4），唯一索引 uk_order_no 兜底 */
    private String generateOrderNo() {
        String prefix = "DD" + LocalDate.now().format(ORDER_NO_DATE);
        String maxNo = baseMapper.selectMaxOrderNo(prefix);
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

    /** 金额默认 0 */
    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 写流转日志（CLAUDE.md 3.1） */
    private void writeLog(Long orderId, OrderAction action, Integer before, Integer after, String remark) {
        OrderLog logEntry = new OrderLog();
        logEntry.setOrderId(orderId);
        logEntry.setAction(action);
        logEntry.setBeforeStatus(before);
        logEntry.setAfterStatus(after);
        logEntry.setOperatorId(UserContext.requireUserId());
        logEntry.setRemark(remark);
        orderLogMapper.insert(logEntry);
    }

    /** 订单 VO 状态译码 */
    private void enrichOrder(SalesOrderVO vo) {
        if (vo == null) {
            return;
        }
        OrderStatus status = OrderStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
    }

    /** 日志 VO 动作/状态译码 */
    private void enrichLog(OrderLogVO vo) {
        if (vo == null) {
            return;
        }
        OrderAction action = OrderAction.ofNullable(vo.getAction());
        vo.setActionName(action == null ? null : action.getDesc());
        OrderStatus before = OrderStatus.ofNullable(vo.getBeforeStatus());
        vo.setBeforeStatusName(before == null ? null : before.getDesc());
        OrderStatus after = OrderStatus.ofNullable(vo.getAfterStatus());
        vo.setAfterStatusName(after == null ? null : after.getDesc());
    }
}

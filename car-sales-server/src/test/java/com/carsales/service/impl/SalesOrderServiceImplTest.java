package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.OrderAction;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.OrderAuditForm;
import com.carsales.dto.OrderCancelForm;
import com.carsales.dto.OrderDeliveryForm;
import com.carsales.dto.OrderForm;
import com.carsales.entity.SalesOrder;
import com.carsales.mapper.OrderLogMapper;
import com.carsales.mapper.SalesOrderMapper;
import com.carsales.service.ContractService;
import com.carsales.service.CustomerService;
import com.carsales.service.RevisitService;
import com.carsales.service.VehicleService;
import com.carsales.vo.CustomerVO;
import com.carsales.vo.SalesOrderVO;
import com.carsales.vo.VehicleVO;
import com.carsales.websocket.MessagePushService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 销售订单服务测试（需求 4.2 / FR-5.1~FR-5.9；红线 CLAUDE.md 3.1 状态机、3.2 防一车多卖、3.3 数据联动）。
 *
 * <p>按 CLAUDE.md 1.2/2.9「状态机、金额计算、权限校验必须有测试」补齐，重点覆盖：</p>
 * <ul>
 *   <li><b>状态机</b>：提交/审核/驳回/撤回/收款确认/取消/交车的合法流转与全部非法跳级拦截；</li>
 *   <li><b>防一车多卖</b>：提交时原子占车失败必须整单失败且订单状态不变更；</li>
 *   <li><b>数据联动</b>：收款确认原子联动车辆「已售」+ 客户「已成交」；交车生成回访任务；</li>
 *   <li><b>金额</b>：定金/折扣缺省补 0、成交价原样落库不被篡改；</li>
 *   <li><b>数据归属权限</b>：SALES 仅本人订单可操作/查看，FINANCE 可看全部，越权 2002。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SalesOrderServiceImplTest {

    /** 管理员 ID */
    private static final Long ADMIN_ID = 1L;

    /** 本人销售顾问 ID（订单归属人） */
    private static final Long SALES_ID = 10L;

    /** 他人销售顾问 ID */
    private static final Long OTHER_SALES_ID = 11L;

    /** 财务 ID */
    private static final Long FINANCE_ID = 20L;

    private static final Long ORDER_ID = 100L;
    private static final Long VEHICLE_ID = 500L;
    private static final Long CUSTOMER_ID = 300L;
    private static final String ORDER_NO = "DD202612010001";

    @Mock
    private SalesOrderMapper salesOrderMapper;

    @Mock
    private OrderLogMapper orderLogMapper;

    @Mock
    private VehicleService vehicleService;

    @Mock
    private CustomerService customerService;

    @Mock
    private ContractService contractService;

    @Mock
    private RevisitService revisitService;

    @Mock
    private MessagePushService messagePushService;

    private SalesOrderServiceImpl salesOrderService;

    /** 初始化 MyBatis-Plus TableInfo，使实体元信息可用（纯单测无 Spring 上下文） */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), SalesOrder.class);
    }

    @BeforeEach
    void setUp() {
        salesOrderService = new SalesOrderServiceImpl(
                orderLogMapper, vehicleService, customerService,
                contractService, revisitService, messagePushService);
        // baseMapper 是 ServiceImpl 父类字段，单测中反射注入 mock
        ReflectionTestUtils.setField(salesOrderService, "baseMapper", salesOrderMapper);

        loginAs(Role.SALES, SALES_ID);

        // 事务提交后回调：单测直接执行，便于断言推送被触发（真实实现在 afterCommit 中执行）
        doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(messagePushService).runAfterCommit(any(Runnable.class));

        // 默认业务协作方均为成功路径，失败用例内单独覆盖
        when(vehicleService.occupyVehicle(VEHICLE_ID)).thenReturn(true);
        when(contractService.existsContract(ORDER_ID)).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        // ThreadLocal 必须清理，避免污染同 JVM 内其他测试（CLAUDE.md 2.6）
        UserContext.clear();
    }

    // ==================================================================
    // 状态机：提交（草稿/已驳回 → 待审核）
    // ==================================================================

    @Test
    @DisplayName("提交：草稿 → 待审核，原子占车并写流转日志")
    void submit_draft_to_pending_success() {
        SalesOrder order = order(OrderStatus.DRAFT);
        mockOrderLoaded(order);

        salesOrderService.submit(ORDER_ID);

        Assertions.assertEquals(OrderStatus.PENDING_AUDIT, order.getStatus());
        Assertions.assertNotNull(order.getSubmitTime());
        verify(vehicleService).occupyVehicle(VEHICLE_ID);
        verify(orderLogMapper).insert(any());
    }

    @Test
    @DisplayName("提交：已驳回 → 待审核（修改后重新提交，FR-5.4）")
    void submit_rejected_to_pending_success() {
        SalesOrder order = order(OrderStatus.REJECTED);
        mockOrderLoaded(order);

        salesOrderService.submit(ORDER_ID);

        Assertions.assertEquals(OrderStatus.PENDING_AUDIT, order.getStatus());
        verify(vehicleService).occupyVehicle(VEHICLE_ID);
    }

    @Test
    @DisplayName("提交：待审核重复提交被拦截（禁止重复占车/重复日志）")
    void submit_from_pending_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));

        assertBizCode(ResultCode.ORDER_STATUS_NOT_ALLOWED, () -> salesOrderService.submit(ORDER_ID));
        verify(vehicleService, never()).occupyVehicle(any());
        verify(orderLogMapper, never()).insert(any());
    }

    @Test
    @DisplayName("提交：已完成订单禁止提交（状态跳级拦截）")
    void submit_from_completed_fails() {
        mockOrderLoaded(order(OrderStatus.COMPLETED));

        assertBizCode(ResultCode.ORDER_STATUS_NOT_ALLOWED, () -> salesOrderService.submit(ORDER_ID));
    }

    @Test
    @DisplayName("防一车多卖：占车失败整单失败，订单状态不变更（CLAUDE.md 3.2）")
    void submit_occupy_fails_keeps_status() {
        SalesOrder order = order(OrderStatus.DRAFT);
        mockOrderLoaded(order);
        when(vehicleService.occupyVehicle(VEHICLE_ID)).thenReturn(false);

        assertBizCode(ResultCode.VEHICLE_SOLD_OR_RESERVED, () -> salesOrderService.submit(ORDER_ID));
        // 红线：失败后订单必须仍是草稿，且不得写流转日志
        Assertions.assertEquals(OrderStatus.DRAFT, order.getStatus());
        verify(orderLogMapper, never()).insert(any());
    }

    // ==================================================================
    // 状态机：审核（待审核 → 已审核 / 已驳回）
    // ==================================================================

    @Test
    @DisplayName("审核通过：待审核 → 已审核，记录审核人与时间")
    void audit_pass_success() {
        SalesOrder order = order(OrderStatus.PENDING_AUDIT);
        mockOrderLoaded(order);
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderAuditForm form = new OrderAuditForm();
        form.setPass(true);

        salesOrderService.audit(ORDER_ID, form);

        Assertions.assertEquals(OrderStatus.AUDITED, order.getStatus());
        Assertions.assertEquals(ADMIN_ID, order.getAuditBy());
        Assertions.assertNotNull(order.getAuditTime());
        verify(vehicleService, never()).releaseVehicle(any());
    }

    @Test
    @DisplayName("审核驳回：待审核 → 已驳回，释放车辆（CLAUDE.md 3.1）")
    void audit_reject_releases_vehicle() {
        SalesOrder order = order(OrderStatus.PENDING_AUDIT);
        mockOrderLoaded(order);
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderAuditForm form = new OrderAuditForm();
        form.setPass(false);
        form.setReason("价格超出授权范围");

        salesOrderService.audit(ORDER_ID, form);

        Assertions.assertEquals(OrderStatus.REJECTED, order.getStatus());
        Assertions.assertEquals("价格超出授权范围", order.getAuditRemark());
        verify(vehicleService).releaseVehicle(VEHICLE_ID);
    }

    @Test
    @DisplayName("审核驳回：未填写原因被拦截（4004）")
    void audit_reject_without_reason_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderAuditForm form = new OrderAuditForm();
        form.setPass(false);

        assertBizCode(ResultCode.ORDER_REJECT_REASON_REQUIRED, () -> salesOrderService.audit(ORDER_ID, form));
    }

    @Test
    @DisplayName("审核：非待审核订单禁止审核（4003）")
    void audit_from_draft_fails() {
        mockOrderLoaded(order(OrderStatus.DRAFT));
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderAuditForm form = new OrderAuditForm();
        form.setPass(true);

        assertBizCode(ResultCode.ORDER_AUDIT_NOT_ALLOWED, () -> salesOrderService.audit(ORDER_ID, form));
    }

    // ==================================================================
    // 状态机：撤回（待审核 → 草稿）
    // ==================================================================

    @Test
    @DisplayName("撤回：待审核 → 草稿，释放车辆")
    void withdraw_success_releases_vehicle() {
        SalesOrder order = order(OrderStatus.PENDING_AUDIT);
        mockOrderLoaded(order);

        salesOrderService.withdraw(ORDER_ID);

        Assertions.assertEquals(OrderStatus.DRAFT, order.getStatus());
        verify(vehicleService).releaseVehicle(VEHICLE_ID);
    }

    @Test
    @DisplayName("撤回：草稿订单禁止撤回（4001）")
    void withdraw_from_draft_fails() {
        mockOrderLoaded(order(OrderStatus.DRAFT));

        assertBizCode(ResultCode.ORDER_STATUS_NOT_ALLOWED, () -> salesOrderService.withdraw(ORDER_ID));
        verify(vehicleService, never()).releaseVehicle(any());
    }

    // ==================================================================
    // 状态机 + 数据联动：收款确认（已审核 → 已完成）
    // ==================================================================

    @Test
    @DisplayName("收款确认：已审核 → 已完成，原子联动车辆已售 + 客户已成交（CLAUDE.md 3.3）")
    void payment_confirm_links_vehicle_and_customer() {
        SalesOrder order = order(OrderStatus.AUDITED);
        mockOrderLoaded(order);
        loginAs(Role.FINANCE, FINANCE_ID);

        salesOrderService.paymentConfirm(ORDER_ID);

        Assertions.assertEquals(OrderStatus.COMPLETED, order.getStatus());
        Assertions.assertNotNull(order.getCompleteTime());
        // 数据联动三件套：订单状态 + 车辆已售 + 客户已成交
        verify(vehicleService).markVehicleSold(VEHICLE_ID);
        verify(customerService).markDealt(CUSTOMER_ID);
        verify(orderLogMapper).insert(any());
    }

    @Test
    @DisplayName("收款确认：非已审核订单被拦截（4005）")
    void payment_confirm_from_pending_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));
        loginAs(Role.FINANCE, FINANCE_ID);

        assertBizCode(ResultCode.ORDER_PAYMENT_NOT_ALLOWED, () -> salesOrderService.paymentConfirm(ORDER_ID));
        verify(vehicleService, never()).markVehicleSold(any());
        verify(customerService, never()).markDealt(any());
    }

    // ==================================================================
    // 状态机 + 权限：取消
    // ==================================================================

    @Test
    @DisplayName("取消：销售顾问取消自己的草稿订单")
    void cancel_draft_by_owner_success() {
        SalesOrder order = order(OrderStatus.DRAFT);
        mockOrderLoaded(order);
        OrderCancelForm form = new OrderCancelForm();
        form.setReason("客户放弃购车");

        salesOrderService.cancel(ORDER_ID, form);

        Assertions.assertEquals(OrderStatus.CANCELED, order.getStatus());
        Assertions.assertEquals(SALES_ID, order.getCancelBy());
        // 草稿不占用车辆，取消不释放
        verify(vehicleService, never()).releaseVehicle(any());
    }

    @Test
    @DisplayName("取消：销售顾问取消自己的待审核订单，释放车辆")
    void cancel_pending_by_owner_releases_vehicle() {
        SalesOrder order = order(OrderStatus.PENDING_AUDIT);
        mockOrderLoaded(order);
        OrderCancelForm form = new OrderCancelForm();

        salesOrderService.cancel(ORDER_ID, form);

        Assertions.assertEquals(OrderStatus.CANCELED, order.getStatus());
        verify(vehicleService).releaseVehicle(VEHICLE_ID);
    }

    @Test
    @DisplayName("取消：销售顾问不得取消已审核订单（Q5，仅 ADMIN）")
    void cancel_audited_by_sales_fails() {
        mockOrderLoaded(order(OrderStatus.AUDITED));
        OrderCancelForm form = new OrderCancelForm();

        assertBizCode(ResultCode.ORDER_CANCEL_NOT_ALLOWED, () -> salesOrderService.cancel(ORDER_ID, form));
    }

    @Test
    @DisplayName("取消：ADMIN 取消已审核订单，车辆回退在库（Q11）")
    void cancel_audited_by_admin_releases_vehicle() {
        SalesOrder order = order(OrderStatus.AUDITED);
        mockOrderLoaded(order);
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderCancelForm form = new OrderCancelForm();
        form.setReason("特殊原因取消");

        salesOrderService.cancel(ORDER_ID, form);

        Assertions.assertEquals(OrderStatus.CANCELED, order.getStatus());
        verify(vehicleService).releaseVehicle(VEHICLE_ID);
    }

    @Test
    @DisplayName("取消：已完成订单是终态，不允许取消（4007）")
    void cancel_completed_fails() {
        mockOrderLoaded(order(OrderStatus.COMPLETED));
        loginAs(Role.ADMIN, ADMIN_ID);
        OrderCancelForm form = new OrderCancelForm();

        assertBizCode(ResultCode.ORDER_CANCEL_NOT_ALLOWED, () -> salesOrderService.cancel(ORDER_ID, form));
    }

    @Test
    @DisplayName("取消：已取消订单禁止重复取消（4007）")
    void cancel_canceled_fails() {
        mockOrderLoaded(order(OrderStatus.CANCELED));
        OrderCancelForm form = new OrderCancelForm();

        assertBizCode(ResultCode.ORDER_CANCEL_NOT_ALLOWED, () -> salesOrderService.cancel(ORDER_ID, form));
    }

    @Test
    @DisplayName("取消：已登记合同的订单禁止取消（4008，须先删合同）")
    void cancel_with_contract_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));
        when(contractService.existsContract(ORDER_ID)).thenReturn(true);
        OrderCancelForm form = new OrderCancelForm();

        assertBizCode(ResultCode.ORDER_CONTRACT_EXISTS, () -> salesOrderService.cancel(ORDER_ID, form));
        verify(vehicleService, never()).releaseVehicle(any());
    }

    // ==================================================================
    // 状态机：交车登记（已完成且未交车 → delivered=1）
    // ==================================================================

    @Test
    @DisplayName("交车：已完成订单登记交车，生成待回访任务（FR-7.3）")
    void delivery_success_creates_revisit_task() {
        SalesOrder order = order(OrderStatus.COMPLETED);
        order.setCompleteTime(LocalDateTime.now().minusDays(1));
        mockOrderLoaded(order);
        OrderDeliveryForm form = new OrderDeliveryForm();
        form.setDeliveryDate(LocalDate.now());

        salesOrderService.delivery(ORDER_ID, form);

        Assertions.assertEquals(1, order.getDelivered());
        Assertions.assertEquals(LocalDate.now(), order.getDeliveryDate());
        Assertions.assertNotNull(order.getDeliveryTime());
        verify(revisitService).createTaskForDelivery(order);
    }

    @Test
    @DisplayName("交车：已交车订单禁止重复登记（4006）")
    void delivery_twice_fails() {
        SalesOrder order = order(OrderStatus.COMPLETED);
        order.setDelivered(1);
        mockOrderLoaded(order);
        OrderDeliveryForm form = new OrderDeliveryForm();
        form.setDeliveryDate(LocalDate.now());

        assertBizCode(ResultCode.ORDER_DELIVERY_NOT_ALLOWED, () -> salesOrderService.delivery(ORDER_ID, form));
        verify(revisitService, never()).createTaskForDelivery(any());
    }

    @Test
    @DisplayName("交车：交车日期不得早于订单完成日期（CLAUDE.md 3.3）")
    void delivery_date_before_complete_fails() {
        SalesOrder order = order(OrderStatus.COMPLETED);
        order.setCompleteTime(LocalDateTime.now());
        mockOrderLoaded(order);
        OrderDeliveryForm form = new OrderDeliveryForm();
        form.setDeliveryDate(LocalDate.now().minusDays(1));

        assertBizCode(ResultCode.PARAM_INVALID, () -> salesOrderService.delivery(ORDER_ID, form));
    }

    @Test
    @DisplayName("交车：非已完成订单禁止交车（4006）")
    void delivery_from_audited_fails() {
        mockOrderLoaded(order(OrderStatus.AUDITED));
        OrderDeliveryForm form = new OrderDeliveryForm();
        form.setDeliveryDate(LocalDate.now());

        assertBizCode(ResultCode.ORDER_DELIVERY_NOT_ALLOWED, () -> salesOrderService.delivery(ORDER_ID, form));
    }

    @Test
    @DisplayName("交车：财务无交车权限（2002，销售顾问本人或 ADMIN）")
    void delivery_by_finance_forbidden() {
        SalesOrder order = order(OrderStatus.COMPLETED);
        mockOrderLoaded(order);
        loginAs(Role.FINANCE, FINANCE_ID);
        OrderDeliveryForm form = new OrderDeliveryForm();
        form.setDeliveryDate(LocalDate.now());

        assertForbidden(() -> salesOrderService.delivery(ORDER_ID, form));
    }

    // ==================================================================
    // 编辑 / 删除限制（FR-5.7）
    // ==================================================================

    @Test
    @DisplayName("编辑：待审核订单只读，须先撤回（4002）")
    void update_pending_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));

        assertBizCode(ResultCode.ORDER_NOT_EDITABLE, () -> salesOrderService.update(ORDER_ID, form()));
    }

    @Test
    @DisplayName("编辑：已完成订单不可修改（4002）")
    void update_completed_fails() {
        mockOrderLoaded(order(OrderStatus.COMPLETED));

        assertBizCode(ResultCode.ORDER_NOT_EDITABLE, () -> salesOrderService.update(ORDER_ID, form()));
    }

    @Test
    @DisplayName("删除：草稿订单可删除（逻辑删除）")
    void delete_draft_success() {
        mockOrderLoaded(order(OrderStatus.DRAFT));
        // MP removeById(id) 内部走 deleteById(entity) 重载（逻辑删除填充），按实体匹配
        when(salesOrderMapper.deleteById(any(SalesOrder.class))).thenReturn(1);

        salesOrderService.delete(ORDER_ID);

        verify(salesOrderMapper).deleteById(any(SalesOrder.class));
    }

    @Test
    @DisplayName("删除：待审核订单不可删除（4002）")
    void delete_pending_fails() {
        mockOrderLoaded(order(OrderStatus.PENDING_AUDIT));

        assertBizCode(ResultCode.ORDER_NOT_EDITABLE, () -> salesOrderService.delete(ORDER_ID));
        verify(salesOrderMapper, never()).deleteById(any());
    }

    // ==================================================================
    // 数据归属权限（CLAUDE.md 2.6）
    // ==================================================================

    @Test
    @DisplayName("越权：销售顾问不得提交他人订单（2002）")
    void submit_others_order_by_sales_forbidden() {
        SalesOrder order = order(OrderStatus.DRAFT);
        order.setSalesId(OTHER_SALES_ID);
        mockOrderLoaded(order);

        assertForbidden(() -> salesOrderService.submit(ORDER_ID));
        verify(vehicleService, never()).occupyVehicle(any());
    }

    @Test
    @DisplayName("越权：销售顾问不得编辑他人订单（2002）")
    void update_others_order_by_sales_forbidden() {
        SalesOrder order = order(OrderStatus.DRAFT);
        order.setSalesId(OTHER_SALES_ID);
        mockOrderLoaded(order);

        assertForbidden(() -> salesOrderService.update(ORDER_ID, form()));
    }

    @Test
    @DisplayName("越权：销售顾问不得查看他人订单详情（2002）")
    void detail_others_order_by_sales_forbidden() {
        SalesOrder order = order(OrderStatus.DRAFT);
        order.setSalesId(OTHER_SALES_ID);
        mockOrderLoaded(order);

        assertForbidden(() -> salesOrderService.getDetail(ORDER_ID));
    }

    @Test
    @DisplayName("权限：财务可查看任意订单详情（FR-5.2 只读范围）")
    void detail_by_finance_success() {
        SalesOrder order = order(OrderStatus.AUDITED);
        order.setSalesId(OTHER_SALES_ID);
        mockOrderLoaded(order);
        loginAs(Role.FINANCE, FINANCE_ID);

        SalesOrderVO vo = salesOrderService.getDetail(ORDER_ID);
        Assertions.assertNotNull(vo);
        Assertions.assertEquals("已审核", vo.getStatusName());
    }

    @Test
    @DisplayName("归属：销售顾问不得用他人客户创建订单（FR-5.1，2002）")
    void create_with_others_customer_forbidden() {
        CustomerVO customer = new CustomerVO();
        customer.setId(CUSTOMER_ID);
        customer.setSalesId(OTHER_SALES_ID);
        when(customerService.getDetail(CUSTOMER_ID)).thenReturn(customer);

        assertForbidden(() -> salesOrderService.create(form()));
    }

    // ==================================================================
    // 金额与订单号
    // ==================================================================

    @Test
    @DisplayName("金额：定金/折扣缺省补 0，成交价原样落库不被篡改")
    void create_defaults_zero_and_keeps_deal_price() {
        CustomerVO customer = new CustomerVO();
        customer.setId(CUSTOMER_ID);
        customer.setSalesId(SALES_ID);
        when(customerService.getDetail(CUSTOMER_ID)).thenReturn(customer);
        VehicleVO vehicle = new VehicleVO();
        vehicle.setId(VEHICLE_ID);
        vehicle.setStatus(VehicleStatus.IN_STOCK.getCode());
        when(vehicleService.getDetail(VEHICLE_ID)).thenReturn(vehicle);
        when(salesOrderMapper.selectMaxOrderNo(anyString())).thenReturn(null);
        when(salesOrderMapper.insert(any(SalesOrder.class))).thenAnswer(inv -> {
            SalesOrder saved = inv.getArgument(0);
            saved.setId(ORDER_ID);
            return 1;
        });
        mockOrderLoaded(order(OrderStatus.DRAFT));

        OrderForm orderForm = form();
        orderForm.setDepositAmount(null);
        orderForm.setDiscountAmount(null);
        salesOrderService.create(orderForm);

        ArgumentCaptor<SalesOrder> captor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(salesOrderMapper).insert(captor.capture());
        SalesOrder saved = captor.getValue();
        Assertions.assertEquals(0, BigDecimal.ZERO.compareTo(saved.getDepositAmount()), "定金缺省应补 0");
        Assertions.assertEquals(0, BigDecimal.ZERO.compareTo(saved.getDiscountAmount()), "折扣缺省应补 0");
        Assertions.assertEquals(0, new BigDecimal("258000.00").compareTo(saved.getDealPrice()), "成交价必须原样落库");
        Assertions.assertEquals(OrderStatus.DRAFT, saved.getStatus());
        Assertions.assertEquals(SALES_ID, saved.getSalesId(), "订单归属创建人本人");
    }

    @Test
    @DisplayName("订单号：DD+yyyyMMdd+4位流水按日递增（CLAUDE.md 3.4）")
    void generate_order_no_sequence() {
        CustomerVO customer = new CustomerVO();
        customer.setId(CUSTOMER_ID);
        customer.setSalesId(SALES_ID);
        when(customerService.getDetail(CUSTOMER_ID)).thenReturn(customer);
        VehicleVO vehicle = new VehicleVO();
        vehicle.setId(VEHICLE_ID);
        vehicle.setStatus(VehicleStatus.IN_STOCK.getCode());
        when(vehicleService.getDetail(VEHICLE_ID)).thenReturn(vehicle);
        String prefix = "DD" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        when(salesOrderMapper.selectMaxOrderNo(prefix)).thenReturn(prefix + "0007");
        when(salesOrderMapper.insert(any(SalesOrder.class))).thenAnswer(inv -> {
            SalesOrder saved = inv.getArgument(0);
            saved.setId(ORDER_ID);
            return 1;
        });
        mockOrderLoaded(order(OrderStatus.DRAFT));

        salesOrderService.create(form());

        ArgumentCaptor<SalesOrder> captor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(salesOrderMapper).insert(captor.capture());
        Assertions.assertEquals(prefix + "0008", captor.getValue().getOrderNo());
    }

    // ==================================================================
    // 辅助方法
    // ==================================================================

    private void loginAs(Role role, Long id) {
        UserContext.set(new LoginUser(id, role.name() + "测试用户", "u" + id, role));
    }

    /** 构造指定状态的订单（归属本人销售顾问） */
    private SalesOrder order(OrderStatus status) {
        SalesOrder order = new SalesOrder();
        order.setId(ORDER_ID);
        order.setOrderNo(ORDER_NO);
        order.setCustomerId(CUSTOMER_ID);
        order.setVehicleId(VEHICLE_ID);
        order.setSalesId(SALES_ID);
        order.setDealPrice(new BigDecimal("258000.00"));
        order.setDepositAmount(new BigDecimal("5000.00"));
        order.setDiscountAmount(new BigDecimal("3000.00"));
        order.setStatus(status);
        order.setDelivered(0);
        return order;
    }

    /** 让 getById / selectOrderDetail 返回指定订单 */
    private void mockOrderLoaded(SalesOrder order) {
        when(salesOrderMapper.selectById(ORDER_ID)).thenReturn(order);
        SalesOrderVO vo = new SalesOrderVO();
        vo.setId(ORDER_ID);
        vo.setOrderNo(order.getOrderNo());
        vo.setSalesId(order.getSalesId());
        vo.setStatus(order.getStatus() == null ? null : order.getStatus().getCode());
        when(salesOrderMapper.selectOrderDetail(ORDER_ID)).thenReturn(vo);
    }

    /** 标准订单表单 */
    private OrderForm form() {
        OrderForm form = new OrderForm();
        form.setCustomerId(CUSTOMER_ID);
        form.setVehicleId(VEHICLE_ID);
        form.setDealPrice(new BigDecimal("258000.00"));
        form.setDepositAmount(new BigDecimal("5000.00"));
        form.setDiscountAmount(new BigDecimal("3000.00"));
        return form;
    }

    /** 断言抛出指定业务错误码的 BizException */
    private void assertBizCode(ResultCode expected, Runnable action) {
        BizException e = Assertions.assertThrows(BizException.class, action::run);
        Assertions.assertEquals(expected.getCode(), e.getCode(),
                "业务错误码不符，期望 " + expected.getCode() + " " + expected.getMsg());
    }

    /** 断言抛出 ForbiddenException（HTTP 403，数据归属越权） */
    private void assertForbidden(Runnable action) {
        Assertions.assertThrows(ForbiddenException.class, action::run,
                "预期数据归属越权应抛 ForbiddenException");
    }
}

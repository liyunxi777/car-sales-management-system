package com.carsales.service.impl;

import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.AlertHandleStatus;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.results.PageResult;
import com.carsales.dto.CustomerQuery;
import com.carsales.dto.OrderQuery;
import com.carsales.dto.StockAlertQuery;
import com.carsales.dto.VehicleQuery;
import com.carsales.service.CustomerService;
import com.carsales.service.SalesOrderService;
import com.carsales.service.StockAlertService;
import com.carsales.service.VehicleService;
import com.carsales.vo.DashboardWorkbenchVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 首页工作台测试（契约 docs/api/13-首页工作台-接口契约.md）。
 *
 * <p>重点覆盖按角色裁剪字段：不可见字段必须为 {@code null}（不得用 0 冒充），
 * 以及 SALES 的数据范围（构造的查询必须带本人 salesId、pageSize=1 只取 total）。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceImplTest {

    private static final Long ADMIN_ID = 1L;

    private static final Long SALES_ID = 10L;

    private static final Long STOCK_ID = 20L;

    private static final Long FINANCE_ID = 30L;

    @Mock
    private CustomerService customerService;

    @Mock
    private SalesOrderService salesOrderService;

    @Mock
    private StockAlertService stockAlertService;

    @Mock
    private VehicleService vehicleService;

    private DashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardServiceImpl(
                customerService, salesOrderService, stockAlertService, vehicleService);

        // 用不同 total 区分各指标，避免「字段串位」也能通过测试
        when(customerService.pageQuery(any())).thenAnswer(inv -> {
            CustomerQuery query = inv.getArgument(0);
            long total;
            if (CustomerService.FOLLOW_DUE_TODAY.equals(query.getFollowDue())) {
                total = 11L;
            } else if (CustomerService.FOLLOW_DUE_OVERDUE.equals(query.getFollowDue())) {
                total = 12L;
            } else {
                total = 30L;
            }
            return PageResult.of(total, new ArrayList<>(), 1, 1);
        });
        when(salesOrderService.pageQuery(any())).thenAnswer(inv -> {
            OrderQuery query = inv.getArgument(0);
            long total;
            if (OrderStatus.DRAFT.getCode().equals(query.getStatus())) {
                total = 21L;
            } else if (OrderStatus.PENDING_AUDIT.getCode().equals(query.getStatus())) {
                total = 22L;
            } else if (OrderStatus.AUDITED.getCode().equals(query.getStatus())) {
                total = 23L;
            } else {
                total = 24L;
            }
            return PageResult.of(total, new ArrayList<>(), 1, 1);
        });
        when(vehicleService.pageQuery(any())).thenAnswer(inv -> {
            VehicleQuery query = inv.getArgument(0);
            long total = VehicleStatus.IN_STOCK.getCode().equals(query.getStatus()) ? 41L : 42L;
            return PageResult.of(total, new ArrayList<>(), 1, 1);
        });
        when(stockAlertService.pageQuery(any())).thenReturn(
                PageResult.of(7L, new ArrayList<>(), 1, 1));
    }

    @AfterEach
    void tearDown() {
        // ThreadLocal 必须清理，避免污染同 JVM 内的其他测试（CLAUDE.md 2.6）
        UserContext.clear();
    }

    private void loginAs(Role role, Long userId) {
        UserContext.set(new LoginUser(userId, role.getDesc(), role.getCode().toLowerCase(), role));
    }

    @Test
    @DisplayName("ADMIN：10 个字段全部返回，数据范围为全部")
    void admin_allFields() {
        loginAs(Role.ADMIN, ADMIN_ID);

        DashboardWorkbenchVO vo = dashboardService.getWorkbench();

        Assertions.assertEquals(Long.valueOf(11L), vo.getFollowToday());
        Assertions.assertEquals(Long.valueOf(12L), vo.getFollowOverdue());
        Assertions.assertEquals(Long.valueOf(30L), vo.getCustomerTotal());
        Assertions.assertEquals(Long.valueOf(21L), vo.getOrderDraft());
        Assertions.assertEquals(Long.valueOf(22L), vo.getOrderPending());
        Assertions.assertEquals(Long.valueOf(23L), vo.getOrderAudited());
        Assertions.assertEquals(Long.valueOf(24L), vo.getOrderCompleted());
        Assertions.assertEquals(Long.valueOf(41L), vo.getVehicleInStock());
        Assertions.assertEquals(Long.valueOf(42L), vo.getVehicleReserved());
        Assertions.assertEquals(Long.valueOf(7L), vo.getAlertUnhandled());

        ArgumentCaptor<CustomerQuery> customerCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        verify(customerService, times(3)).pageQuery(customerCaptor.capture());
        customerCaptor.getAllValues().forEach(q -> {
            Assertions.assertNull(q.getSalesId());
            Assertions.assertEquals(Long.valueOf(1L), q.getPageSize());
        });

        ArgumentCaptor<OrderQuery> orderCaptor = ArgumentCaptor.forClass(OrderQuery.class);
        verify(salesOrderService, times(4)).pageQuery(orderCaptor.capture());
        orderCaptor.getAllValues().forEach(q -> {
            Assertions.assertNull(q.getSalesId());
            Assertions.assertEquals(Long.valueOf(1L), q.getPageSize());
        });
    }

    @Test
    @DisplayName("SALES：只返回客户/跟进/订单 7 个字段，且全部限定本人")
    void sales_onlyOwnFields() {
        loginAs(Role.SALES, SALES_ID);

        DashboardWorkbenchVO vo = dashboardService.getWorkbench();

        Assertions.assertEquals(Long.valueOf(11L), vo.getFollowToday());
        Assertions.assertEquals(Long.valueOf(12L), vo.getFollowOverdue());
        Assertions.assertEquals(Long.valueOf(30L), vo.getCustomerTotal());
        Assertions.assertEquals(Long.valueOf(21L), vo.getOrderDraft());
        Assertions.assertEquals(Long.valueOf(22L), vo.getOrderPending());
        Assertions.assertEquals(Long.valueOf(23L), vo.getOrderAudited());
        Assertions.assertEquals(Long.valueOf(24L), vo.getOrderCompleted());
        // 不可见字段必须为 null，不得用 0 冒充
        Assertions.assertNull(vo.getVehicleInStock());
        Assertions.assertNull(vo.getVehicleReserved());
        Assertions.assertNull(vo.getAlertUnhandled());

        ArgumentCaptor<CustomerQuery> customerCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        verify(customerService, times(3)).pageQuery(customerCaptor.capture());
        customerCaptor.getAllValues().forEach(q -> {
            Assertions.assertEquals(SALES_ID, q.getSalesId());
            Assertions.assertEquals(Long.valueOf(1L), q.getPageSize());
        });
        Assertions.assertEquals(CustomerService.FOLLOW_DUE_TODAY,
                customerCaptor.getAllValues().get(0).getFollowDue());

        ArgumentCaptor<OrderQuery> orderCaptor = ArgumentCaptor.forClass(OrderQuery.class);
        verify(salesOrderService, times(4)).pageQuery(orderCaptor.capture());
        orderCaptor.getAllValues().forEach(q -> Assertions.assertEquals(SALES_ID, q.getSalesId()));

        verify(vehicleService, never()).pageQuery(any());
        verify(stockAlertService, never()).pageQuery(any());
    }

    @Test
    @DisplayName("STOCK：只返回车辆在库/已预定与未处理预警 3 个字段")
    void stock_onlyVehicleAndAlertFields() {
        loginAs(Role.STOCK, STOCK_ID);

        DashboardWorkbenchVO vo = dashboardService.getWorkbench();

        Assertions.assertEquals(Long.valueOf(41L), vo.getVehicleInStock());
        Assertions.assertEquals(Long.valueOf(42L), vo.getVehicleReserved());
        Assertions.assertEquals(Long.valueOf(7L), vo.getAlertUnhandled());
        Assertions.assertNull(vo.getFollowToday());
        Assertions.assertNull(vo.getFollowOverdue());
        Assertions.assertNull(vo.getCustomerTotal());
        Assertions.assertNull(vo.getOrderDraft());
        Assertions.assertNull(vo.getOrderPending());
        Assertions.assertNull(vo.getOrderAudited());
        Assertions.assertNull(vo.getOrderCompleted());

        ArgumentCaptor<StockAlertQuery> alertCaptor = ArgumentCaptor.forClass(StockAlertQuery.class);
        verify(stockAlertService).pageQuery(alertCaptor.capture());
        Assertions.assertEquals(AlertHandleStatus.UNHANDLED.getCode(), alertCaptor.getValue().getHandleStatus());
        Assertions.assertEquals(Long.valueOf(1L), alertCaptor.getValue().getPageSize());

        verify(customerService, never()).pageQuery(any());
        verify(salesOrderService, never()).pageQuery(any());
    }

    @Test
    @DisplayName("FINANCE：只返回待审核/已审核/已完成订单 3 个字段（不含草稿）")
    void finance_onlyOrderTodoFields() {
        loginAs(Role.FINANCE, FINANCE_ID);

        DashboardWorkbenchVO vo = dashboardService.getWorkbench();

        Assertions.assertEquals(Long.valueOf(22L), vo.getOrderPending());
        Assertions.assertEquals(Long.valueOf(23L), vo.getOrderAudited());
        Assertions.assertEquals(Long.valueOf(24L), vo.getOrderCompleted());
        Assertions.assertNull(vo.getOrderDraft());
        Assertions.assertNull(vo.getFollowToday());
        Assertions.assertNull(vo.getFollowOverdue());
        Assertions.assertNull(vo.getCustomerTotal());
        Assertions.assertNull(vo.getVehicleInStock());
        Assertions.assertNull(vo.getVehicleReserved());
        Assertions.assertNull(vo.getAlertUnhandled());

        ArgumentCaptor<OrderQuery> orderCaptor = ArgumentCaptor.forClass(OrderQuery.class);
        verify(salesOrderService, times(3)).pageQuery(orderCaptor.capture());
        List<OrderQuery> queries = orderCaptor.getAllValues();
        Assertions.assertEquals(OrderStatus.PENDING_AUDIT.getCode(), queries.get(0).getStatus());
        Assertions.assertEquals(OrderStatus.AUDITED.getCode(), queries.get(1).getStatus());
        Assertions.assertEquals(OrderStatus.COMPLETED.getCode(), queries.get(2).getStatus());
        queries.forEach(q -> {
            Assertions.assertNull(q.getSalesId());
            Assertions.assertEquals(Long.valueOf(1L), q.getPageSize());
        });

        verify(customerService, never()).pageQuery(any());
        verify(vehicleService, never()).pageQuery(any());
        verify(stockAlertService, never()).pageQuery(any());
    }
}

package com.carsales.service.impl;

import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.AlertHandleStatus;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.CustomerQuery;
import com.carsales.dto.OrderQuery;
import com.carsales.dto.StockAlertQuery;
import com.carsales.dto.VehicleQuery;
import com.carsales.service.CustomerService;
import com.carsales.service.DashboardService;
import com.carsales.service.SalesOrderService;
import com.carsales.service.StockAlertService;
import com.carsales.service.VehicleService;
import com.carsales.vo.DashboardWorkbenchVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 首页工作台服务实现。
 *
 * <p>本批只做「聚合编排」，不新写统计 SQL、不改既有 Service 签名：一律
 * 「构造 Query + pageSize=1 + 读 total」取数，数据范围（SALES 本人）由各业务 Service
 * 按 {@code UserContext} 统一裁决，避免工作台另造一套权限口径。</p>
 *
 * <p>按 CLAUDE.md 2.1 不注入他模块 Mapper，只允许注入
 * {@link CustomerService} / {@link SalesOrderService} / {@link StockAlertService} / {@link VehicleService}。</p>
 */
@Slf4j
@Service
public class DashboardServiceImpl implements DashboardService {

    private final CustomerService customerService;
    private final SalesOrderService salesOrderService;
    private final StockAlertService stockAlertService;
    private final VehicleService vehicleService;

    public DashboardServiceImpl(CustomerService customerService,
                                SalesOrderService salesOrderService,
                                StockAlertService stockAlertService,
                                VehicleService vehicleService) {
        this.customerService = customerService;
        this.salesOrderService = salesOrderService;
        this.stockAlertService = stockAlertService;
        this.vehicleService = vehicleService;
    }

    @Override
    public DashboardWorkbenchVO getWorkbench() {
        LoginUser user = UserContext.require();
        DashboardWorkbenchVO vo = new DashboardWorkbenchVO();
        Role role = user.getRole();
        if (role == null) {
            throw new ForbiddenException(ResultCode.ROLE_NOT_ALLOWED);
        }

        // 按角色只填充可见字段；未赋值字段保持 null（前端不渲染，不以 0 冒充）
        switch (role) {
            case ADMIN:
                fillCustomerMetrics(vo, null);
                fillOrderMetrics(vo, null);
                fillStockMetrics(vo);
                break;
            case SALES:
                // 本人数据范围：查询显式带 salesId，各 Service 内部还会再次强制覆盖
                fillCustomerMetrics(vo, user.getId());
                fillOrderMetrics(vo, user.getId());
                break;
            case STOCK:
                fillStockMetrics(vo);
                break;
            case FINANCE:
                vo.setOrderPending(countOrders(OrderStatus.PENDING_AUDIT, null));
                vo.setOrderAudited(countOrders(OrderStatus.AUDITED, null));
                vo.setOrderCompleted(countOrders(OrderStatus.COMPLETED, null));
                break;
            default:
                throw new ForbiddenException(ResultCode.ROLE_NOT_ALLOWED);
        }

        log.debug("首页工作台：userId={}, role={}", user.getId(), role);
        return vo;
    }

    /** 客户/跟进指标（ADMIN 全部；SALES 本人） */
    private void fillCustomerMetrics(DashboardWorkbenchVO vo, Long salesId) {
        vo.setFollowToday(countCustomers(CustomerService.FOLLOW_DUE_TODAY, salesId));
        vo.setFollowOverdue(countCustomers(CustomerService.FOLLOW_DUE_OVERDUE, salesId));
        vo.setCustomerTotal(countCustomers(null, salesId));
    }

    /** 订单指标（ADMIN 全部；SALES 本人） */
    private void fillOrderMetrics(DashboardWorkbenchVO vo, Long salesId) {
        vo.setOrderDraft(countOrders(OrderStatus.DRAFT, salesId));
        vo.setOrderPending(countOrders(OrderStatus.PENDING_AUDIT, salesId));
        vo.setOrderAudited(countOrders(OrderStatus.AUDITED, salesId));
        vo.setOrderCompleted(countOrders(OrderStatus.COMPLETED, salesId));
    }

    /** 库存指标（ADMIN/STOCK） */
    private void fillStockMetrics(DashboardWorkbenchVO vo) {
        vo.setVehicleInStock(countVehicles(VehicleStatus.IN_STOCK));
        vo.setVehicleReserved(countVehicles(VehicleStatus.RESERVED));
        vo.setAlertUnhandled(countUnhandledAlerts());
    }

    private long countCustomers(String followDue, Long salesId) {
        CustomerQuery query = new CustomerQuery();
        query.setFollowDue(followDue);
        query.setSalesId(salesId);
        query.setPageSize(1L);
        return customerService.pageQuery(query).getTotal();
    }

    private long countOrders(OrderStatus status, Long salesId) {
        OrderQuery query = new OrderQuery();
        query.setStatus(status.getCode());
        query.setSalesId(salesId);
        query.setPageSize(1L);
        return salesOrderService.pageQuery(query).getTotal();
    }

    private long countVehicles(VehicleStatus status) {
        VehicleQuery query = new VehicleQuery();
        query.setStatus(status.getCode());
        query.setPageSize(1L);
        return vehicleService.pageQuery(query).getTotal();
    }

    private long countUnhandledAlerts() {
        StockAlertQuery query = new StockAlertQuery();
        query.setHandleStatus(AlertHandleStatus.UNHANDLED.getCode());
        query.setPageSize(1L);
        return stockAlertService.pageQuery(query).getTotal();
    }
}

package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.OrderAuditForm;
import com.carsales.dto.OrderCancelForm;
import com.carsales.dto.OrderDeliveryForm;
import com.carsales.dto.OrderForm;
import com.carsales.dto.OrderQuery;
import com.carsales.service.SalesOrderService;
import com.carsales.vo.OrderLogVO;
import com.carsales.vo.SalesOrderVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 销售订单接口（FR-5.1 ~ FR-5.9）。
 *
 * <p>契约：{@code docs/api/07-销售订单-接口契约.md}；状态命令见 CLAUDE.md 2.3。</p>
 */
@Validated
@RestController
@RequestMapping("/sales-orders")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    public SalesOrderController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    /** 分页查询（ADMIN/FINANCE 全部，SALES 本人） */
    @GetMapping
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<PageResult<SalesOrderVO>> page(@Valid OrderQuery query) {
        return Result.success(salesOrderService.pageQuery(query));
    }

    /** 订单详情 */
    @GetMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<SalesOrderVO> detail(@PathVariable Long id) {
        return Result.success(salesOrderService.getDetail(id));
    }

    /** 流转日志 */
    @GetMapping("/{id}/logs")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<List<OrderLogVO>> logs(@PathVariable Long id) {
        return Result.success(salesOrderService.listLogs(id));
    }

    /** 创建草稿 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole(Role.SALES)
    public Result<SalesOrderVO> create(@Valid @RequestBody OrderForm form) {
        return Result.success("订单创建成功", salesOrderService.create(form));
    }

    /** 编辑（草稿/已驳回） */
    @PutMapping("/{id}")
    @RequireRole(Role.SALES)
    public Result<SalesOrderVO> update(@PathVariable Long id, @Valid @RequestBody OrderForm form) {
        return Result.success("订单已更新", salesOrderService.update(id, form));
    }

    /** 删除（草稿/已驳回） */
    @DeleteMapping("/{id}")
    @RequireRole(Role.SALES)
    public Result<Void> delete(@PathVariable Long id) {
        salesOrderService.delete(id);
        return Result.success("删除成功", null);
    }

    /** 提交审核 */
    @PostMapping("/{id}/submit")
    @RequireRole(Role.SALES)
    public Result<SalesOrderVO> submit(@PathVariable Long id) {
        return Result.success("已提交审核", salesOrderService.submit(id));
    }

    /** 审核（通过/驳回） */
    @PostMapping("/{id}/audit")
    @RequireRole(Role.ADMIN)
    public Result<SalesOrderVO> audit(@PathVariable Long id, @Valid @RequestBody OrderAuditForm form) {
        return Result.success("审核完成", salesOrderService.audit(id, form));
    }

    /** 撤回（待审核→草稿） */
    @PostMapping("/{id}/withdraw")
    @RequireRole(Role.SALES)
    public Result<SalesOrderVO> withdraw(@PathVariable Long id) {
        return Result.success("已撤回", salesOrderService.withdraw(id));
    }

    /** 收款确认 */
    @PostMapping("/{id}/payment-confirm")
    @RequireRole(Role.FINANCE)
    public Result<SalesOrderVO> paymentConfirm(@PathVariable Long id) {
        return Result.success("收款确认完成", salesOrderService.paymentConfirm(id));
    }

    /** 取消 */
    @PostMapping("/{id}/cancel")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<SalesOrderVO> cancel(@PathVariable Long id, @RequestBody(required = false) OrderCancelForm form) {
        return Result.success("订单已取消", salesOrderService.cancel(id, form == null ? new OrderCancelForm() : form));
    }

    /** 交车登记 */
    @PostMapping("/{id}/delivery")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<SalesOrderVO> delivery(@PathVariable Long id, @Valid @RequestBody OrderDeliveryForm form) {
        return Result.success("交车登记完成", salesOrderService.delivery(id, form));
    }
}

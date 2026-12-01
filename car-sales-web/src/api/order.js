import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 销售订单接口（需求 5.5，FR-5.x）。
 *
 * 契约：docs/api/07-销售订单-接口契约.md（事实源）。
 * 状态命令：提交/审核/撤回/收款确认/取消/交车，禁止前端直接 PATCH status（CLAUDE.md 2.3）。
 */

// ---------------- 查询与 CRUD ----------------

/**
 * 订单分页列表。
 * @param {{keyword?: string, status?: number, salesId?: number,
 *          startTime?: string, endTime?: string, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<SalesOrderVO>
 */
export function pageOrders(query) {
  return http.get('/sales-orders', compact(query))
}

/** 订单详情 */
export function getOrder(id) {
  return http.get(`/sales-orders/${id}`)
}

/** 订单流转日志 */
export function listOrderLogs(id) {
  return http.get(`/sales-orders/${id}/logs`)
}

/**
 * 创建订单草稿。
 * @param {{customerId: number, vehicleId: number, dealPrice: string|number,
 *          depositAmount?: string|number, discountAmount?: string|number, remark?: string}} form
 */
export function createOrder(form) {
  return http.post('/sales-orders', form)
}

/** 编辑订单（草稿/已驳回） */
export function updateOrder(id, form) {
  return http.put(`/sales-orders/${id}`, form)
}

/** 删除订单（草稿/已驳回） */
export function deleteOrder(id) {
  return http.delete(`/sales-orders/${id}`)
}

// ---------------- 状态命令 ----------------

/** 提交审核（原子占车） */
export function submitOrder(id) {
  return http.post(`/sales-orders/${id}/submit`)
}

/** 审核（body: { pass, reason }） */
export function auditOrder(id, form) {
  return http.post(`/sales-orders/${id}/audit`, form)
}

/** 撤回（待审核→草稿） */
export function withdrawOrder(id) {
  return http.post(`/sales-orders/${id}/withdraw`)
}

/** 收款确认 */
export function paymentConfirmOrder(id) {
  return http.post(`/sales-orders/${id}/payment-confirm`)
}

/** 取消（body: { reason }） */
export function cancelOrder(id, reason) {
  return http.post(`/sales-orders/${id}/cancel`, compact({ reason }))
}

/** 交车登记（body: { deliveryDate }） */
export function deliveryOrder(id, deliveryDate) {
  return http.post(`/sales-orders/${id}/delivery`, { deliveryDate })
}

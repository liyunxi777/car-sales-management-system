import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 客户与跟进接口（需求 5.3，FR-3.x）。
 *
 * 契约：docs/api/06-客户管理-接口契约.md（事实源）。
 * 权限：查询四角色（SALES 服务端强制本人）；新增/编辑/删除 ADMIN、SALES；
 *       转移归属仅 ADMIN；跟进查询 ADMIN/SALES/FINANCE，新增 ADMIN/SALES（后端 @RequireRole 兜底）。
 */

// ---------------- 客户档案 ----------------

/**
 * 客户分页列表（姓名/电话关键字、意向等级、状态、来源、归属销售、意向车型、跟进到期筛选）。
 * @param {{keyword?: string, intentLevel?: string, status?: number, source?: number,
 *          salesId?: number, modelId?: number, followDue?: string, pageNum: number,
 *          pageSize: number}} query
 * @returns {Promise} data 为 PageResult<CustomerVO>
 */
export function pageCustomers(query) {
  return http.get('/customers', compact(query))
}

/** 客户详情（含跟进记录 followUps） */
export function getCustomer(id) {
  return http.get(`/customers/${id}`)
}

/**
 * 新增客户（SALES 默认本人；ADMIN 可传 salesId 分配归属）。
 * @param {{name: string, gender?: number, phone: string, intentBrandId?: number,
 *          intentModelId?: number, intentLevel?: string, source: number, salesId?: number,
 *          nextFollowTime?: string, remark?: string}} form
 */
export function createCustomer(form) {
  return http.post('/customers', form)
}

/** 编辑客户（不更新归属与状态） */
export function updateCustomer(id, form) {
  return http.put(`/customers/${id}`, form)
}

/** 删除客户（已关联订单后端返回 4013 拒绝） */
export function deleteCustomer(id) {
  return http.delete(`/customers/${id}`)
}

/** 转移归属（仅 ADMIN） */
export function assignCustomer(id, salesId) {
  return http.patch(`/customers/${id}/assign`, { salesId })
}

// ---------------- 跟进记录 ----------------

/** 某客户跟进记录列表（按时间倒序） */
export function listFollowUps(customerId) {
  return http.get(`/customers/${customerId}/follow-ups`)
}

/**
 * 跟进记录总览分页列表（跨客户，独立跟进记录页）。
 * @param {{keyword?: string, followWay?: number, salesId?: number,
 *          followTimeStart?: string, followTimeEnd?: string, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<FollowRecordVO>
 */
export function pageFollowUps(query) {
  return http.get('/follow-ups', compact(query))
}

/**
 * 新增跟进记录。
 * @param {{followWay: number, content: string, followTime?: string, nextFollowTime?: string}} form
 */
export function addFollowUp(customerId, form) {
  return http.post(`/customers/${customerId}/follow-ups`, form)
}

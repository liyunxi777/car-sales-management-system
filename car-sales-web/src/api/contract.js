import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 购车合同接口（需求 5.6，FR-6.x）。
 *
 * 契约：docs/api/08-合同管理-接口契约.md（事实源）。
 */

/**
 * 合同分页列表。
 * @param {{keyword?: string, status?: number, salesId?: number,
 *          signDateStart?: string, signDateEnd?: string, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<ContractVO>
 */
export function pageContracts(query) {
  return http.get('/contracts', compact(query))
}

/** 合同详情 */
export function getContract(id) {
  return http.get(`/contracts/${id}`)
}

/**
 * 创建合同。
 * @param {{orderId: number, contractNo?: string, dealPrice?: string|number,
 *          depositAmount?: string|number, signDate: string, deliveryDate?: string,
 *          status?: number, remark?: string}} form
 */
export function createContract(form) {
  return http.post('/contracts', form)
}

/** 编辑合同 */
export function updateContract(id, form) {
  return http.put(`/contracts/${id}`, form)
}

/** 删除合同（仅 ADMIN） */
export function deleteContract(id) {
  return http.delete(`/contracts/${id}`)
}

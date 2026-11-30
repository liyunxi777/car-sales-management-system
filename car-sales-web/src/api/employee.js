import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 员工管理接口（需求 5.9，FR-9.1 ~ FR-9.3）。
 *
 * 契约：docs/api/03-员工管理-接口契约.md（事实源），本文件路径与字段须与其一致。
 * 全部接口仅 ADMIN 可调用；**无删除接口**——离职置停用（FR-9.2）。
 */

/**
 * 分页查询员工。
 * @param {{keyword?: string, role?: string, status?: number, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<EmployeeVO>
 */
export function pageEmployees(query) {
  return http.get('/employees', compact(query))
}

/**
 * 员工详情。
 * @param {string|number} id
 */
export function getEmployee(id) {
  return http.get(`/employees/${id}`)
}

/**
 * 新增员工。密码由服务端取初始密码，响应中一次性返回明文。
 * @param {{name: string, account: string, role: string, phone: string, remark?: string}} form
 * @returns {Promise} data 为 `{ employee, initialPassword }`
 */
export function createEmployee(form) {
  return http.post('/employees', form)
}

/**
 * 全量修改基本资料（姓名/电话/备注）。
 * 账号不可改；角色与状态须走 patchEmployee。
 * @param {string|number} id
 * @param {object} form
 */
export function updateEmployee(id, form) {
  return http.put(`/employees/${id}`, form)
}

/**
 * 部分修改状态/角色（停用、调岗）。
 * @param {string|number} id
 * @param {{status?: number, role?: string}} form 至少传一项
 */
export function patchEmployee(id, form) {
  return http.patch(`/employees/${id}`, compact(form))
}

/**
 * 重置密码为初始密码，被重置者旧 token 立即失效。
 * @param {string|number} id
 * @returns {Promise} data 为 `{ initialPassword }`
 */
export function resetEmployeePassword(id) {
  return http.post(`/employees/${id}/reset-password`)
}

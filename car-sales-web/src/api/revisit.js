import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 售后回访接口（需求 5.7，FR-7.x）。
 *
 * 契约：docs/api/09-售后回访-接口契约.md（事实源）。
 * 权限：任务/记录查询 ADMIN、SALES、FINANCE（SALES 服务端强制本人）；
 *       登记回访、关闭任务 ADMIN、SALES（后端 @RequireRole 兜底）。
 */

/**
 * 回访任务分页列表。
 * @param {{status?: number, salesId?: number, planDateStart?: string, planDateEnd?: string,
 *          pageNum: number, pageSize: number}} query
 */
export function pageRevisitTasks(query) {
  return http.get('/revisits/tasks', compact(query))
}

/** 回访任务详情（含回访记录 records） */
export function getRevisitTask(id) {
  return http.get(`/revisits/tasks/${id}`)
}

/** 关闭回访任务 */
export function closeRevisitTask(id) {
  return http.post(`/revisits/tasks/${id}/close`)
}

/**
 * 回访记录分页列表。
 * @param {{satisfaction?: number, orderId?: number, salesId?: number,
 *          visitTimeStart?: string, visitTimeEnd?: string, pageNum: number, pageSize: number}} query
 */
export function pageRevisitRecords(query) {
  return http.get('/revisits/records', compact(query))
}

/**
 * 登记回访。
 * @param {{orderId: number, taskId?: number, visitWay: number, visitType: number,
 *          content: string, satisfaction?: number, needFollow?: number, visitTime?: string}} form
 */
export function addRevisitRecord(form) {
  return http.post('/revisits/records', form)
}

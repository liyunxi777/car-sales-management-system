import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 异步导出任务接口（CLAUDE.md 2.3「异步导出接口」）。
 *
 * 提交与查询分离：`POST /api/export-tasks` 立即返回任务对象，
 * 前端轮询或收到站内消息后再取下载地址。
 */

/**
 * 提交导出任务。
 * @param {{reportType: string, params?: object}} data reportType 取值见 REPORT_TYPE
 * @returns {Promise} data 为任务对象 `{ id, status: 1 }`
 */
export function createExportTask(data) {
  return http.post('/export-tasks', data)
}

/**
 * 分页查询本人导出记录（ADMIN 可查全部），按创建时间倒序。
 * @param {{status?: number, reportType?: string, pageNum: number, pageSize: number}} query
 */
export function pageExportTasks(query) {
  return http.get('/export-tasks', compact(query))
}

/**
 * 查询单任务状态；status=2（ExportStatus 成功）时返回下载地址。
 * @param {string|number} id
 */
export function getExportTask(id) {
  return http.get(`/export-tasks/${id}`, null, { silent: true })
}

/**
 * 下载导出文件（xlsx）。
 * 仅任务发起人或 ADMIN 可下载，他人任务后端返回 403。
 * @param {string|number} id
 * @returns {Promise} AxiosResponse，data 为 Blob
 */
export function downloadExportFile(id) {
  return http.download(`/export-tasks/${id}/file`)
}

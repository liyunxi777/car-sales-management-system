import { ElMessage, ElMessageBox } from 'element-plus'

/**
 * UI 交互工具。
 *
 * 集中处理二次确认与提示，保证全站文案与交互一致
 * （CLAUDE.md 2.7：危险操作必须 ElMessageBox.confirm 二次确认）。
 */

/**
 * 危险操作二次确认（删除、驳回、取消订单等）。
 * @param {string} message 提示内容
 * @param {{title?: string, type?: string, confirmText?: string}} [options]
 * @returns {Promise<boolean>} 用户确认返回 true；取消时抛出 'cancel'，调用方可 catch 忽略
 */
export function confirmDanger(message, options = {}) {
  return ElMessageBox.confirm(message, options.title || '操作确认', {
    type: options.type || 'warning',
    confirmButtonText: options.confirmText || '确定',
    cancelButtonText: '取消',
    closeOnClickModal: false,
    closeOnPressEscape: true
  }).then(() => true)
}

/** 轻提示快捷方法，统一默认文案 */
export const notify = {
  success: msg => ElMessage.success(msg || '操作成功'),
  error: msg => ElMessage.error(msg || '操作失败'),
  warning: msg => ElMessage.warning(msg),
  info: msg => ElMessage.info(msg)
}

/**
 * 把 Blob 落成文件下载（导出任务 FR-10.9）。
 * @param {Blob} blob 文件流
 * @param {string} filename 含扩展名，如 '销售统计.xlsx'
 */
export function downloadBlob(blob, filename) {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

/**
 * 从下载响应中解析文件名：优先取 Content-Disposition，失败用兜底名。
 * @param {import('axios').AxiosResponse} response responseType 为 blob 的响应
 * @param {string} fallback 兜底文件名
 * @returns {string}
 */
export function resolveFilename(response, fallback) {
  const disposition = response?.headers?.['content-disposition'] || ''
  // 兼容 filename*=UTF-8''xxx 与 filename="xxx" 两种写法
  const utf8Match = /filename\*=(?:UTF-8'')?([^;]+)/i.exec(disposition)
  const plainMatch = /filename="?([^";]+)"?/i.exec(disposition)
  const raw = (utf8Match?.[1] || plainMatch?.[1] || '').trim()
  if (!raw) return fallback
  try {
    return decodeURIComponent(raw)
  } catch {
    return raw
  }
}

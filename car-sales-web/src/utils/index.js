import Decimal from 'decimal.js'

/**
 * 工具函数集。
 *
 * 金额相关一律走 decimal.js，禁止 parseFloat 直接累加（CLAUDE.md 2.7）。
 */

/**
 * 金额格式化：后端返回字符串金额，前端按字符串处理，仅用于展示。
 * @param {string|number|null} value 金额
 * @param {number} fraction 小数位，默认 2
 * @returns {string} 形如 12,345.60 的字符串；空值返回 '-'
 */
export function formatMoney(value, fraction = 2) {
  if (value === null || value === undefined || value === '') return '-'
  try {
    const d = new Decimal(value)
    return d.toFixed(fraction).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  } catch {
    return String(value)
  }
}

/**
 * 金额相加（十进制精确），用于表单小计等场景。
 * @param  {...(string|number)} values 待相加的值，忽略 null/undefined/''
 * @returns {string} 和的字符串形式
 */
export function addMoney(...values) {
  const total = values
    .filter(v => v !== null && v !== undefined && v !== '')
    .reduce((acc, v) => acc.plus(new Decimal(v)), new Decimal(0))
  return total.toFixed(2)
}

/**
 * 日期时间格式化：后端已全局返回 `yyyy-MM-dd HH:mm:ss`（CLAUDE.md 2.3），
 * 此函数仅用于前端本地时间（如心跳、日志）。
 * @param {Date} date
 * @returns {string}
 */
export function formatDateTime(date = new Date()) {
  const pad = n => String(n).padStart(2, '0')
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ` +
    `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
  )
}

/**
 * 移除对象中值为 null / undefined / '' 的键。
 * 列表查询提交前调用，避免把空条件拼进 query string。
 * @param {object} obj
 * @returns {object} 新对象
 */
export function compact(obj) {
  const result = {}
  Object.keys(obj || {}).forEach(key => {
    const value = obj[key]
    if (value !== null && value !== undefined && value !== '') {
      result[key] = value
    }
  })
  return result
}

/**
 * 深拷贝（结构化克隆），用于表单初始值备份与重置。
 * @param {*} value
 * @returns {*}
 */
export function deepClone(value) {
  if (value === null || typeof value !== 'object') return value
  return structuredClone(value)
}

/** 休眠指定毫秒，用于测试与重连退避 */
export function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

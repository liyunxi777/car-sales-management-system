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
 * 日期/时间展示格式化：兼容后端可能下发的两种形态——
 * 字符串（`yyyy-MM-dd` / `yyyy-MM-dd HH:mm:ss`）或 LocalDate/LocalDateTime 的数组形式
 * （`[2026,11,30]` / `[2026,11,30,19,41,13]`）。
 * @param {string|number[]|null} value 原始值
 * @param {boolean} [withTime] 是否带时间；true 时截取到秒
 * @returns {string} 格式化结果；空值返回 '-'
 */
export function formatDate(value, withTime = false) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value === 'string') {
    return withTime ? value.slice(0, 19) : value.slice(0, 10)
  }
  if (Array.isArray(value)) {
    const [y, m, d, hh, mm, ss] = value
    const pad = n => String(n).padStart(2, '0')
    const date = `${y}-${pad(m)}-${pad(d)}`
    if (withTime && hh !== undefined) {
      return `${date} ${pad(hh)}:${pad(mm ?? 0)}:${pad(ss ?? 0)}`
    }
    return date
  }
  return String(value)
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
 * 按白名单从路由 query 中取值，白名单外的参数一律忽略。
 *
 * 用于首页卡片 / 站内消息等深链落地：只接受页面明确支持的参数，
 * 防止外部拼参改变页面行为。
 * @param {object} source 路由 query 对象（route.query）
 * @param {string[]} allowed 允许的参数名
 * @returns {object} 仅含白名单内非空值的新对象
 */
export function pickQuery(source, allowed) {
  const result = {}
  allowed.forEach(key => {
    const value = source?.[key]
    if (value !== null && value !== undefined && value !== '') {
      result[key] = Array.isArray(value) ? value[0] : value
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

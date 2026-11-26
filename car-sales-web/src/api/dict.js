import { http } from '@/utils/request'

/**
 * 编码字典接口（CLAUDE.md 2.5）。
 *
 * 下拉选项统一由 `GET /api/dicts/{dictCode}` 读取字典表，
 * 禁止在前端硬编码状态名称；`dictCode` 取值见 `utils/constants.js` 的 DICT_CODE。
 * 该接口在后端 AuthInterceptor 中被排除鉴权（登录页也需要字典），可匿名访问。
 */

/**
 * 按字典编码查询字典项列表。
 * @param {string} dictCode 字典编码，如 'OrderStatus'
 * @returns {Promise} data 为 `[{ value, name, sortNo, remark }]`
 */
export function getDictItems(dictCode) {
  return http.get(`/dicts/${dictCode}`, null, { silent: true })
}

/**
 * 批量查询多个字典（减少请求数）。
 * @param {string[]} dictCodes
 * @returns {Promise} data 为 `{ [dictCode]: items[] }`
 */
export function getDictItemsBatch(dictCodes) {
  return http.get('/dicts', { dictCodes: dictCodes.join(',') }, { silent: true })
}

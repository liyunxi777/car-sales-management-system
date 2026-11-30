import { http } from '@/utils/request'

/**
 * 编码字典接口（CLAUDE.md 2.5）。
 *
 * 下拉选项统一由 `GET /api/dicts/{dictCode}` 读取字典表，
 * 禁止在前端硬编码状态名称；`dictCode` 取值见 `utils/constants.js` 的 DICT_CODE。
 * 该接口需登录（需求 3.3），契约见 docs/api/02-编码字典-接口契约.md。
 */

/**
 * 按字典编码查询启用的字典项，按 sortNo 升序。
 * @param {string} dictCode 字典编码，如 'OrderStatus'
 * @returns {Promise} data 为 `[{ value, name, sortNo, remark }]`，未知编码返回空数组
 */
export function getDictItems(dictCode) {
  return http.get(`/dicts/${dictCode}`, null, { silent: true })
}

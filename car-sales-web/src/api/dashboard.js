import { http } from '@/utils/request'

/**
 * 首页角色工作台接口。
 *
 * 契约：docs/api/13-首页工作台-接口契约.md（事实源）。
 *
 * 按当前登录角色返回可见指标，无权查看的字段返回 null（前端据此不渲染该卡，
 * 不能用 0 冒充「不可见」）；真实计数为 0 时正常返回 0。
 *
 * 字段：
 * - followToday / followOverdue：今日待跟进 / 已逾期跟进（SALES 服务端限定本人）
 * - customerTotal：客户总量（SALES 为本人客户）
 * - orderDraft / orderPending / orderAudited / orderCompleted：订单状态计数
 * - vehicleInStock / vehicleReserved：在库 / 已预定车辆
 * - alertUnhandled：未处理库存预警
 *
 * 请求失败由首页自行渲染「加载失败 + 重试」，故 silent 关闭全局错误弹窗，
 * 避免一次失败在页面顶部弹错、卡片区又提示一次。
 */
export function getWorkbench() {
  return http.get('/dashboard/workbench', null, { silent: true })
}

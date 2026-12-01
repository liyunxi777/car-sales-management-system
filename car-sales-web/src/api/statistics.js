import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 数据统计接口（需求 5.10，FR-10.x）。
 *
 * 契约：docs/api/10-数据统计-接口契约.md（事实源）。
 * 权限：销售统计 ADMIN/FINANCE；库存统计 ADMIN/STOCK；客户统计仅 ADMIN（后端 @RequireRole 兜底）。
 */

/**
 * 车辆销售统计（汇总 + 月度趋势 + 品牌/车型/销售维度）。
 * @param {{startDate?: string, endDate?: string}} query
 */
export function getSalesStatistics(query = {}) {
  return http.get('/statistics/sales', compact(query))
}

/** 库存统计（在库总数、库存总值、预警数、按车型） */
export function getStockStatistics() {
  return http.get('/statistics/stock')
}

/** 客户与回访统计（总量/新增/转化率 + 意向/来源/销售维度 + 回访满意度） */
export function getCustomerStatistics(query = {}) {
  return http.get('/statistics/customer', compact(query))
}

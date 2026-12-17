import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 车辆档案与库存接口（需求 5.2 / 5.4，FR-2.x / FR-4.x）。
 *
 * 契约：docs/api/05-车辆档案与库存-接口契约.md（事实源）。
 * 权限：查询四角色；新增/编辑 ADMIN、STOCK；删除 ADMIN；预警处理 ADMIN、STOCK（后端 @RequireRole 兜底）。
 */

// ---------------- 车辆档案 ----------------

/**
 * 车辆分页列表（品牌/车型/颜色/状态/VIN 关键字筛选）。
 * @param {{brandId?: number, modelId?: number, color?: string, status?: number,
 *          vinCode?: string, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<VehicleVO>
 */
export function pageVehicles(query) {
  return http.get('/vehicles', compact(query))
}

/** 车辆详情 */
export function getVehicle(id) {
  return http.get(`/vehicles/${id}`)
}

/**
 * 新增入库（服务端固定状态「在库」）。
 * @param {{modelId: number, vinCode: string, color: string, fuelType: number, gearboxType: number,
 *          guidePrice: number, salePrice: number, engineNo?: string, produceDate?: string,
 *          inboundDate: string, remark?: string}} form
 */
export function createVehicle(form) {
  return http.post('/vehicles', form)
}

/** 编辑（VIN 不可改） */
export function updateVehicle(id, form) {
  return http.put(`/vehicles/${id}`, form)
}

/** 删除（仅 ADMIN；已售后端返回 4012 拒绝） */
export function deleteVehicle(id) {
  return http.delete(`/vehicles/${id}`)
}

/** 各车型在库数量汇总 */
export function getStockSummary() {
  return http.get('/vehicles/stock-summary')
}

// ---------------- 库存预警 ----------------

/**
 * 库存预警分页列表。
 *
 * `modelId` 用于消息落地（BizType.VEHICLE_MODEL → `/stock/alert?modelId=`）按车型筛选，
 * 后端入参与本前端改动并行开发，前端按契约先透传；后端未支持时该参数会被忽略，不影响查询。
 * @param {{handleStatus?: number, alertType?: number, modelId?: number, pageNum: number,
 *          pageSize: number}} query
 * @returns {Promise} data 为 PageResult<StockAlertVO>
 */
export function pageStockAlerts(query) {
  return http.get('/stock-alerts', compact(query))
}

/** 标记预警已处理 */
export function handleStockAlert(id, remark) {
  return http.patch(`/stock-alerts/${id}/handle`, compact({ remark }))
}

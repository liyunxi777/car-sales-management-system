import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 品牌车型分类接口（需求 5.9，FR-9.4 ~ FR-9.7）。
 *
 * 契约：docs/api/04-品牌车型分类-接口契约.md（事实源），本文件路径与字段须与其一致。
 * 权限：查询对全部登录角色开放，写操作仅 ADMIN（后端 @RequireRole 兜底）。
 */

// ---------------- 品牌 ----------------

/**
 * 品牌分页列表（名称模糊、状态筛选）。
 * @param {{keyword?: string, status?: number, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<BrandVO>
 */
export function pageBrands(query) {
  return http.get('/brands', compact(query))
}

/**
 * 品牌详情。
 * @param {string|number} id
 */
export function getBrand(id) {
  return http.get(`/brands/${id}`)
}

/**
 * 品牌下拉选项：仅启用，不分页、不截断。
 * @returns {Promise} data 为 BrandOptionVO[]（{ id, brandName }）
 */
export function getBrandOptions() {
  return http.get('/brands/options')
}

/**
 * 新增品牌（服务端固定写入启用状态）。
 * @param {{brandName: string, sortNo?: number, remark?: string, logoPath?: string}} form
 * @returns {Promise} data 为 BrandVO
 */
export function createBrand(form) {
  return http.post('/brands', form)
}

/**
 * 修改品牌资料（名称/排序/备注；状态走 patchBrandStatus）。
 * @param {string|number} id
 * @param {{brandName: string, sortNo?: number, remark?: string, logoPath?: string}} form
 */
export function updateBrand(id, form) {
  return http.put(`/brands/${id}`, form)
}

/**
 * 启用/停用品牌。
 * @param {string|number} id
 * @param {0|1} status
 */
export function patchBrandStatus(id, status) {
  return http.patch(`/brands/${id}`, { status })
}

/** 删除品牌（逻辑删除；其下有车型时后端返回 3012 拒绝）。 */
export function deleteBrand(id) {
  return http.delete(`/brands/${id}`)
}

// ---------------- 车型 ----------------

/**
 * 车型分页列表（品牌、名称、状态筛选）。
 * @param {{brandId?: number, keyword?: string, status?: number, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<VehicleModelVO>
 */
export function pageVehicleModels(query) {
  return http.get('/vehicle-models', compact(query))
}

/**
 * 车型详情。
 * @param {string|number} id
 */
export function getVehicleModel(id) {
  return http.get(`/vehicle-models/${id}`)
}

/**
 * 车型下拉选项：仅启用，可按品牌过滤（车辆录入先选品牌再选车型，FR-2.7）。
 * @param {string|number} [brandId]
 * @returns {Promise} data 为 ModelOptionVO[]
 */
export function getModelOptions(brandId) {
  return http.get('/vehicle-models/options', compact({ brandId }))
}

/**
 * 新增车型（服务端固定写入启用状态）。
 * @param {{brandId: number, modelName: string, priceMin?: string|number, priceMax?: string|number,
 *          stockAlertMin?: number, stockAlertMax?: number, remark?: string}} form
 * @returns {Promise} data 为 VehicleModelVO
 */
export function createVehicleModel(form) {
  return http.post('/vehicle-models', form)
}

/**
 * 修改车型资料（名称/价格/阈值/备注/品牌；状态走 patchModelStatus）。
 * @param {string|number} id
 * @param {object} form
 */
export function updateVehicleModel(id, form) {
  return http.put(`/vehicle-models/${id}`, form)
}

/**
 * 启用/停用车型。
 * @param {string|number} id
 * @param {0|1} status
 */
export function patchModelStatus(id, status) {
  return http.patch(`/vehicle-models/${id}`, { status })
}

/** 删除车型（逻辑删除；被车辆引用时后端返回 3013 拒绝）。 */
export function deleteVehicleModel(id) {
  return http.delete(`/vehicle-models/${id}`)
}

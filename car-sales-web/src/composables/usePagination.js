import { ref, reactive } from 'vue'

/**
 * 列表页分页组合式函数（CLAUDE.md 2.7：列表页统一结构 搜索区 + 按钮区 + 表格 + 分页）。
 *
 * 用法：
 * ```js
 * const { tableData, loading, pagination, query, load, search, reset, reloadAfterRemove } =
 *   usePagination(pageVehicles, { brandId: '', status: '' })
 * ```
 *
 * 说明：
 * - 后端 `PageResult` 结构为 `{ total, records, pageNum, pageSize }`，records 为空时是空数组；
 * - 请求失败时抛出 `error` 标记而非静默当作空列表（页面据此渲染「加载失败 + 重试」）：
 *   首次失败清空数据，刷新失败保留上次数据，由页面提示「刷新失败，显示上次数据」；
 * - `loaded` 表示是否至少成功加载过一次，用于区分「首次骨架」与「刷新遮罩」；
 * - 错误提示已由 axios 拦截器统一处理，本函数只负责状态；
 * - 删除最后一页的唯一一条记录后用 `reloadAfterRemove` 自动回退一页，避免停留空白页。
 */

/** 默认分页参数 */
const DEFAULT_PAGE = { pageNum: 1, pageSize: 10 }

/**
 * @param {(params: object) => Promise} fetcher 分页查询接口，接收 `{ ...query, pageNum, pageSize }`
 * @param {object} [initialQuery] 查询条件初始值，reset 时回到该形态
 * @param {{defaultPageSize?: number, pageSizes?: number[]}} [config]
 */
export function usePagination(fetcher, initialQuery = {}, config = {}) {
  const tableData = ref([])
  const loading = ref(false)
  /** 最近一次请求是否失败（每次 load 开始重置为 false） */
  const error = ref(false)
  /** 是否至少成功加载过一次：区分「首次骨架」与「刷新遮罩」 */
  const loaded = ref(false)
  const query = reactive({ ...initialQuery })
  const pagination = reactive({
    total: 0,
    pageNum: DEFAULT_PAGE.pageNum,
    pageSize: config.defaultPageSize || DEFAULT_PAGE.pageSize,
    pageSizes: config.pageSizes || [10, 20, 50, 100]
  })

  /**
   * 执行查询。
   * @param {object} [extraParams] 额外参数，与查询条件、分页参数合并
   * @returns {Promise<object>} 后端分页数据，失败时返回空分页对象
   */
  async function load(extraParams = {}) {
    loading.value = true
    error.value = false
    try {
      const res = await fetcher({
        ...query,
        ...extraParams,
        pageNum: pagination.pageNum,
        pageSize: pagination.pageSize
      })
      const data = res?.data || {}
      tableData.value = Array.isArray(data.records) ? data.records : []
      pagination.total = Number(data.total ?? 0)
      loaded.value = true
      return data
    } catch {
      // 首次失败清空（页面渲染错误态）；刷新失败保留旧数据（页面提示「显示上次数据」）
      if (!loaded.value) {
        tableData.value = []
        pagination.total = 0
      }
      error.value = true
      return { total: pagination.total, records: tableData.value }
    } finally {
      loading.value = false
    }
  }

  /** 按条件查询：回到第一页后加载 */
  function search() {
    pagination.pageNum = 1
    return load()
  }

  /** 重置查询条件并重新加载 */
  function reset() {
    Object.keys(query).forEach(key => {
      query[key] = initialQuery[key] ?? ''
    })
    pagination.pageNum = 1
    return load()
  }

  /** 页码变化 */
  function handlePageChange(pageNum) {
    pagination.pageNum = pageNum
    return load()
  }

  /** 每页条数变化：回到第一页，避免页码越界 */
  function handleSizeChange(size) {
    pagination.pageSize = size
    pagination.pageNum = 1
    return load()
  }

  /**
   * 删除后刷新：当前页已空且非第一页时回退一页。
   * @param {number} [removedCount=1] 本次删除的记录数
   */
  function reloadAfterRemove(removedCount = 1) {
    if (tableData.value.length <= removedCount && pagination.pageNum > 1) {
      pagination.pageNum -= 1
    }
    return load()
  }

  return {
    tableData,
    loading,
    error,
    loaded,
    query,
    pagination,
    load,
    search,
    reset,
    handlePageChange,
    handleSizeChange,
    reloadAfterRemove
  }
}

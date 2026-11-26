import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getDictItems } from '@/api/dict'

/**
 * 字典 store。
 *
 * 下拉选项统一由 `GET /api/dicts/{dictCode}` 读取（CLAUDE.md 2.5），
 * 前端按 dictCode 缓存，同一字典一次会话只请求一次。
 */
export const useDictStore = defineStore('dict', () => {
  /** { [dictCode]: [{ value, name, sortNo, remark }] } */
  const dictMap = ref({})
  /** 进行中的请求，避免同一字典并发重复拉取 */
  const pending = new Map()

  /** 是否已缓存指定字典 */
  function has(dictCode) {
    return Array.isArray(dictMap.value[dictCode])
  }

  /**
   * 加载单个字典（带缓存）。
   * @param {string} dictCode 字典编码，取 DICT_CODE 常量
   * @param {boolean} force 是否强制刷新
   * @returns {Promise<Array>} 字典项数组，失败时返回空数组而不是 null
   */
  async function load(dictCode, force = false) {
    if (!dictCode) return []
    if (!force && has(dictCode)) return dictMap.value[dictCode]
    if (pending.has(dictCode)) return pending.get(dictCode)

    const task = getDictItems(dictCode)
      .then(res => {
        const items = Array.isArray(res.data) ? res.data : []
        dictMap.value[dictCode] = items
        return items
      })
      .catch(() => {
        // 字典拉取失败不阻断页面渲染，返回空数组由调用方降级展示编码值
        dictMap.value[dictCode] = []
        return []
      })
      .finally(() => {
        pending.delete(dictCode)
      })

    pending.set(dictCode, task)
    return task
  }

  /**
   * 批量加载字典。
   * @param {string[]} dictCodes
   * @returns {Promise<void>}
   */
  async function loadBatch(dictCodes) {
    await Promise.all((dictCodes || []).map(code => load(code)))
  }

  /**
   * 按编码取中文名称，供表格列与详情展示使用。
   * @param {string} dictCode
   * @param {string|number} value 编码值
   * @param {string} fallback 未命中时的兜底展示，默认原值
   */
  function getName(dictCode, value, fallback) {
    const items = dictMap.value[dictCode]
    if (!Array.isArray(items)) return fallback ?? value ?? '-'
    const hit = items.find(item => String(item.value) === String(value))
    return hit ? hit.name : (fallback ?? value ?? '-')
  }

  /** 清空缓存（退出登录时调用） */
  function clear() {
    dictMap.value = {}
    pending.clear()
  }

  /** 当前已缓存的字典映射（只读用途） */
  const all = computed(() => dictMap.value)

  return { all, has, load, loadBatch, getName, clear }
})

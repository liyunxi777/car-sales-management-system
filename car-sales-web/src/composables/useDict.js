import { computed, ref } from 'vue'
import { useDictStore } from '@/store/dict'

/**
 * 字典组合式函数：为页面提供下拉选项与编码译名能力。
 *
 * 用法：
 * ```js
 * // 单个字典
 * const { options, label } = useDict(DICT_CODE.ORDER_STATUS)
 * // options 为 ref<Array<{label, value}>>，label(1) → '待审核'
 *
 * // 多个字典：从 map 上按编码取
 * const { map } = useDicts(DICT_CODE.ORDER_STATUS, DICT_CODE.INTENT_LEVEL)
 * // map.OrderStatus.options / map.OrderStatus.label(1)
 * ```
 *
 * 字典 store 按 dictCode 缓存，同一字典一次会话只请求一次；
 * 未加载完成前 options 为空数组、译名返回兜底值，页面不会出现 undefined。
 */

/**
 * 加载单个字典。
 * @param {string} dictCode 字典编码，取 DICT_CODE 常量
 * @param {{force?: boolean}} [config] force=true 跳过缓存重新拉取
 */
export function useDict(dictCode, config = {}) {
  const dictStore = useDictStore()
  const loaded = ref(false)

  dictStore.load(dictCode, config.force).then(() => {
    loaded.value = true
  })

  /** 下拉选项，形如 [{ label, value }] */
  const options = computed(() => {
    const items = dictStore.all[dictCode]
    if (!Array.isArray(items)) return []
    return items.map(item => ({ label: item.name, value: item.value }))
  })

  /**
   * 编码 → 中文名称，用于表格列与详情展示。
   * @param {string|number} value 编码值
   * @param {string} [fallback] 未命中时的兜底，默认返回原值
   */
  function label(value, fallback) {
    return dictStore.getName(dictCode, value, fallback)
  }

  return { loaded, options, label }
}

/**
 * 加载多个字典，返回以 dictCode 为键的映射。
 * @param {...string} dictCodes
 * @returns {{loaded: import('vue').Ref<boolean>, map: Record<string, {options: import('vue').ComputedRef<Array>, label: Function}>}}
 */
export function useDicts(...dictCodes) {
  const dictStore = useDictStore()
  const loaded = ref(false)

  dictStore.loadBatch(dictCodes).then(() => {
    loaded.value = true
  })

  const map = {}
  dictCodes.forEach(dictCode => {
    map[dictCode] = {
      options: computed(() => {
        const items = dictStore.all[dictCode]
        if (!Array.isArray(items)) return []
        return items.map(item => ({ label: item.name, value: item.value }))
      }),
      label: (value, fallback) => dictStore.getName(dictCode, value, fallback)
    }
  })

  return { loaded, map }
}

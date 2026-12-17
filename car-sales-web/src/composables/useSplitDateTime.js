import { ref, watch } from 'vue'

/**
 * 「日期 + 时分秒」拆分输入组合式函数。
 *
 * 表单里的时间字段（如 `nextFollowTime`）后端要求 `yyyy-MM-dd HH:mm:ss`，
 * 但界面用 el-date-picker（选日期）+ el-time-picker（选时分秒）两个控件更直观，
 * 此函数把两者的选择结果自动拼回源对象的字段，并把已有值反向拆到两个控件。
 *
 * @param {object} source 承载时间字段的响应式对象（reactive）
 * @param {string} key 时间字段名，如 'nextFollowTime'
 * @returns {{date: import('vue').Ref<string>, time: import('vue').Ref<string>,
 *            sync: () => void}} date/time 为两个控件的 v-model，sync 用于回填
 */
export function useSplitDateTime(source, key) {
  const date = ref('')
  const time = ref('')
  watch([date, time], ([d, t]) => {
    source[key] = d ? `${d} ${t || '00:00:00'}` : ''
  })
  const sync = () => {
    const v = source[key] || ''
    date.value = v ? v.slice(0, 10) : ''
    time.value = v ? v.slice(11, 19) || '00:00:00' : ''
  }
  return { date, time, sync }
}

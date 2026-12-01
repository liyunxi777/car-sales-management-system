/**
 * ECharts 图表主题（黑金风格）。
 * 取值与 `assets/styles/variables.scss` 设计 token 一致：
 * 深金 $gold-deep #a6884a、香槟金 $gold #c9a96a、浅金 $gold-soft #efe3c8、米纸白 $paper #f6f5f1。
 * 用于统计图表（折线/柱状/饼图）的系列色、坐标轴与分隔线配色。
 */

export const CHART = {
  /** 主色：深金 */
  gold: '#a6884a',
  /** 辅助：香槟金 */
  goldLight: '#c9a96a',
  /** 辅助：浅金 */
  goldSoft: '#efe3c8',
  /** 轴线 */
  axisLine: '#e7e3d9',
  /** 轴标签文字 */
  axisLabel: '#8a8578',
  /** 分隔线 */
  splitLine: '#efece4'
}

/** 系列色板：香槟金/古铜渐进色，用于多系列柱状图与饼图 */
export const CHART_PALETTE = [
  '#a6884a',
  '#c9a96a',
  '#d9c08c',
  '#8a6f3e',
  '#b39a62',
  '#e0d0a8',
  '#6e5a34',
  '#c0a16b'
]

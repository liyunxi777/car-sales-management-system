<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form inline @submit.prevent>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
            @change="loadData"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 汇总卡片（加载骨架同高；失败且无数据时显示 —） -->
    <div class="stat-cards">
      <template v-if="statLoading && !statLoaded">
        <div v-for="n in 4" :key="n" class="stat-card">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="text" style="width: 45%" />
              <el-skeleton-item variant="h1" style="width: 60%; height: 28px; margin-top: 12px" />
            </template>
          </el-skeleton>
        </div>
      </template>
      <template v-else>
        <div class="stat-card">
          <div class="stat-card__label">客户总量</div>
          <div class="stat-card__value">{{ cardValue('totalCount', 0) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">新增客户数</div>
          <div class="stat-card__value">{{ cardValue('newCount', 0) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">成交转化率</div>
          <div class="stat-card__value">{{ cardValue('conversionRate', '0.00') }}%</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">回访总次数</div>
          <div class="stat-card__value">{{ cardValue('revisitCount', 0) }}</div>
        </div>
      </template>
    </div>

    <div class="chart-row">
      <!-- 意向等级分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">意向等级分布</div>
        <div class="chart-box" style="height: 280px">
          <div ref="intentRef" class="chart" style="height: 280px"></div>
          <div v-if="statLoading && !statLoaded" class="chart-overlay chart-overlay--skeleton">
            <div class="chart-skeleton">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="rect" style="width: 100%; height: 100%" />
                </template>
              </el-skeleton>
            </div>
          </div>
          <div v-else-if="statError" class="chart-overlay">
            <div class="chart-state">
              <p class="chart-state__title">图表加载失败</p>
              <el-button type="primary" size="small" :icon="Refresh" @click="loadData">
                重试
              </el-button>
            </div>
          </div>
          <div v-else-if="!hasIntent" class="chart-overlay">
            <div class="chart-state">
              <el-empty :image-size="70" description="暂无统计数据" />
              <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
            </div>
          </div>
        </div>
      </div>
      <!-- 客户来源分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">客户来源分布</div>
        <div class="chart-box" style="height: 280px">
          <div ref="sourceRef" class="chart" style="height: 280px"></div>
          <div v-if="statLoading && !statLoaded" class="chart-overlay chart-overlay--skeleton">
            <div class="chart-skeleton">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="rect" style="width: 100%; height: 100%" />
                </template>
              </el-skeleton>
            </div>
          </div>
          <div v-else-if="statError" class="chart-overlay">
            <div class="chart-state">
              <p class="chart-state__title">图表加载失败</p>
              <el-button type="primary" size="small" :icon="Refresh" @click="loadData">
                重试
              </el-button>
            </div>
          </div>
          <div v-else-if="!hasSource" class="chart-overlay">
            <div class="chart-state">
              <el-empty :image-size="70" description="暂无统计数据" />
              <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="chart-row">
      <!-- 满意度分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">回访满意度分布</div>
        <div class="chart-box" style="height: 280px">
          <div ref="satisRef" class="chart" style="height: 280px"></div>
          <div v-if="statLoading && !statLoaded" class="chart-overlay chart-overlay--skeleton">
            <div class="chart-skeleton">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="rect" style="width: 100%; height: 100%" />
                </template>
              </el-skeleton>
            </div>
          </div>
          <div v-else-if="statError" class="chart-overlay">
            <div class="chart-state">
              <p class="chart-state__title">图表加载失败</p>
              <el-button type="primary" size="small" :icon="Refresh" @click="loadData">
                重试
              </el-button>
            </div>
          </div>
          <div v-else-if="!hasSatis" class="chart-overlay">
            <div class="chart-state">
              <el-empty :image-size="70" description="暂无统计数据" />
              <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
            </div>
          </div>
        </div>
      </div>
      <!-- 按销售顾问表格 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">按销售顾问</div>
        <div class="chart-box" style="height: 280px">
          <el-table :data="data.byStaff || []" border stripe height="280">
            <template #empty>
              <el-empty description="暂无统计数据" :image-size="60" />
            </template>
            <el-table-column prop="name" label="销售顾问" />
            <el-table-column prop="value" label="客户数" width="90" align="center" />
            <el-table-column prop="amount" label="成交量" width="90" align="center" />
          </el-table>
          <div v-if="statLoading && !statLoaded" class="chart-overlay chart-overlay--skeleton">
            <div class="chart-skeleton">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="rect" style="width: 100%; height: 100%" />
                </template>
              </el-skeleton>
            </div>
          </div>
          <div v-else-if="statError" class="chart-overlay">
            <div class="chart-state">
              <p class="chart-state__title">图表加载失败</p>
              <el-button type="primary" size="small" :icon="Refresh" @click="loadData">
                重试
              </el-button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 客户统计页（需求 5.10，FR-10.6 ~ FR-10.8）。
 * 权限：仅 ADMIN（路由 meta 控制，后端 @RequireRole 兜底）。
 * 三态（界面规格 §6.3）：首次加载骨架 / 失败重试 / 无数据空态（全 0 也算空态，调用 chart.clear()）。
 */
import { computed, nextTick, onActivated, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { getCustomerStatistics } from '@/api/statistics'
import { CHART, CHART_PALETTE } from '@/utils/chartTheme'

const dateRange = ref([])
const data = reactive({})
const intentRef = ref(null)
const sourceRef = ref(null)
const satisRef = ref(null)

const statLoading = ref(false)
const statLoaded = ref(false)
const statError = ref(false)

let intentChart = null
let sourceChart = null
let satisChart = null

function buildQuery() {
  return {
    startDate: dateRange.value?.[0] || '',
    endDate: dateRange.value?.[1] || ''
  }
}

function hasPositiveValue(list) {
  return Array.isArray(list) && list.some(item => Number(item?.value) > 0)
}

const hasIntent = computed(() => hasPositiveValue(data.byIntent))
const hasSource = computed(() => hasPositiveValue(data.bySource))
const hasSatis = computed(() => hasPositiveValue(data.bySatisfaction))

function cardValue(key, fallback) {
  if (statError.value && !statLoaded.value) return '—'
  return data[key] ?? fallback
}

async function loadData() {
  if (!statLoaded.value) {
    statLoading.value = true
    statError.value = false
  }
  try {
    const res = await getCustomerStatistics(buildQuery())
    Object.keys(data).forEach(k => delete data[k])
    Object.assign(data, res?.data || {})
    statLoaded.value = true
    statError.value = false
    await nextTick()
    renderCharts()
    // 渲染后按当前容器尺寸重算：防异步回来时容器 0 宽高（keep-alive 切页竞态）
    nextTick(onResize)
  } catch {
    statError.value = true
  } finally {
    statLoading.value = false
  }
}

/**
 * 取容器上的 ECharts 实例；没有则新建。
 * 用 getInstanceByDom 兜底：keep-alive 切页后 DOM 重挂 / 实例已 dispose 时，
 * 避免拿旧实例往脱离文档的画布上 setOption 导致空白。
 */
function getChart(chartVar, el) {
  if (!el) return chartVar
  return echarts.getInstanceByDom(el) || echarts.init(el)
}

function renderPie(refEl, chartVar, list) {
  if (!hasPositiveValue(list)) {
    // 无数据（或全 0）：清掉旧画布，由模板渲染空态，不留空白坐标轴
    chartVar?.clear()
    return chartVar
  }
  chartVar = getChart(chartVar, refEl.value)
  if (!chartVar) return chartVar
  chartVar.setOption(
    {
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      color: CHART_PALETTE,
      series: [
        {
          type: 'pie',
          radius: ['40%', '65%'],
          data: (list || []).map(i => ({ name: i.name, value: i.value })),
          itemStyle: { borderColor: '#fff', borderWidth: 2 },
          label: { color: CHART.axisLabel }
        }
      ]
    },
    true
  )
  return chartVar
}

function renderCharts() {
  intentChart = renderPie(intentRef, intentChart, data.byIntent)
  sourceChart = renderPie(sourceRef, sourceChart, data.bySource)
  satisChart = renderPie(satisRef, satisChart, data.bySatisfaction)
}

function onResize() {
  intentChart?.resize()
  sourceChart?.resize()
  satisChart?.resize()
}

let activated = false

onMounted(() => {
  loadData()
  window.addEventListener('resize', onResize)
})

// keep-alive 回到本页只触发 onActivated：重拉数据 + 重绘，解决切页后图表偶发空白
onActivated(() => {
  if (!activated) {
    activated = true
    return
  }
  loadData()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  intentChart?.dispose()
  sourceChart?.dispose()
  satisChart?.dispose()
  intentChart = null
  sourceChart = null
  satisChart = null
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.stat-cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 18px 20px;
  background-color: $card;
  border: 1px solid $line;
  border-radius: $radius;
  box-shadow: $shadow;

  &__label {
    font-size: 13px;
    color: $ink-2;
  }

  &__value {
    margin-top: 8px;
    font-size: 26px;
    font-weight: 700;
    color: $ink;
    font-variant-numeric: tabular-nums;
  }
}

.chart-card {
  padding: 16px;
  background-color: $card;
  border: 1px solid $line;
  border-radius: $radius;
  box-shadow: $shadow;

  &__title {
    margin-bottom: 12px;
    font-size: 14px;
    font-weight: 600;
    color: $ink;
  }

  &--half {
    width: calc(50% - 8px);
  }
}

.chart-row {
  display: flex;
  gap: 16px;
  margin-bottom: 16px;
}

.chart-box {
  position: relative;
}

.chart-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background-color: $card;
}

.chart-skeleton {
  width: 100%;
  height: 100%;

  :deep(.el-skeleton) {
    width: 100%;
    height: 100%;
  }
}

.chart-state {
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
  text-align: center;

  &__title {
    margin: 0 0 10px;
    font-size: 13px;
    color: $ink-2;
  }

  &__desc {
    margin: 4px 0 0;
    font-size: 12px;
    color: $ink-2;
  }

  :deep(.el-empty) {
    padding: 0;
  }
}
</style>

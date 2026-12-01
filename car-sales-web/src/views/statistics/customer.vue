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

    <!-- 汇总卡片 -->
    <div class="stat-cards">
      <div class="stat-card">
        <div class="stat-card__label">客户总量</div>
        <div class="stat-card__value">{{ data.totalCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-card__label">新增客户数</div>
        <div class="stat-card__value">{{ data.newCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-card__label">成交转化率</div>
        <div class="stat-card__value">{{ data.conversionRate ?? '0.00' }}%</div>
      </div>
      <div class="stat-card">
        <div class="stat-card__label">回访总次数</div>
        <div class="stat-card__value">{{ data.revisitCount ?? 0 }}</div>
      </div>
    </div>

    <div class="chart-row">
      <!-- 意向等级分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">意向等级分布</div>
        <div ref="intentRef" class="chart" style="height: 280px"></div>
      </div>
      <!-- 客户来源分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">客户来源分布</div>
        <div ref="sourceRef" class="chart" style="height: 280px"></div>
      </div>
    </div>

    <div class="chart-row">
      <!-- 满意度分布 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">回访满意度分布</div>
        <div ref="satisRef" class="chart" style="height: 280px"></div>
      </div>
      <!-- 按销售顾问表格 -->
      <div class="chart-card chart-card--half">
        <div class="chart-card__title">按销售顾问</div>
        <el-table :data="data.byStaff || []" border stripe height="280">
          <el-table-column prop="name" label="销售顾问" />
          <el-table-column prop="value" label="客户数" width="90" align="center" />
          <el-table-column prop="amount" label="成交量" width="90" align="center" />
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 客户统计页（需求 5.10，FR-10.6 ~ FR-10.8）。
 * 权限：仅 ADMIN（路由 meta 控制，后端 @RequireRole 兜底）。
 */
import { nextTick, onActivated, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { getCustomerStatistics } from '@/api/statistics'
import { CHART, CHART_PALETTE } from '@/utils/chartTheme'

const dateRange = ref([])
const data = reactive({})
const intentRef = ref(null)
const sourceRef = ref(null)
const satisRef = ref(null)

let intentChart = null
let sourceChart = null
let satisChart = null

function buildQuery() {
  return {
    startDate: dateRange.value?.[0] || '',
    endDate: dateRange.value?.[1] || ''
  }
}

async function loadData() {
  const res = await getCustomerStatistics(buildQuery())
  Object.keys(data).forEach(k => delete data[k])
  Object.assign(data, res?.data || {})
  renderCharts()
  // 渲染后按当前容器尺寸重算：防异步回来时容器 0 宽高（keep-alive 切页竞态）
  nextTick(onResize)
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
  chartVar = getChart(chartVar, refEl.value)
  if (!chartVar) return chartVar
  chartVar.setOption({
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
  })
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

onMounted(() => {
  loadData()
  window.addEventListener('resize', onResize)
})

// keep-alive 回到本页只触发 onActivated：重拉数据 + 重绘，解决切页后图表偶发空白
onActivated(() => {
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
.stat-cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 20px;
  background-color: #fff;
  border-radius: 8px;

  &__label {
    font-size: 13px;
    color: #909399;
  }

  &__value {
    margin-top: 8px;
    font-size: 26px;
    font-weight: 700;
    color: #303133;
  }
}

.chart-card {
  padding: 16px;
  background-color: #fff;
  border-radius: 8px;

  &__title {
    margin-bottom: 12px;
    font-size: 14px;
    font-weight: 600;
    color: #303133;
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
</style>

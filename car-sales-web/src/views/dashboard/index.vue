<template>
  <div class="page-container dashboard">
    <!-- 欢迎区 -->
    <el-card shadow="never" class="dashboard__welcome">
      <div class="dashboard__hello">
        <div>
          <div class="dashboard__title">欢迎回来，{{ userStore.userName || '同事' }}</div>
          <div class="dashboard__sub text-muted">
            {{ roleLabel }} · 账号 {{ userStore.userInfo?.account || '-' }}
          </div>
        </div>
        <el-tag type="primary" size="large">{{ roleLabel }}</el-tag>
      </div>
    </el-card>

    <!-- 销售统计面板（ADMIN / FINANCE，与后端 @RequireRole 一致） -->
    <template v-if="canViewSales">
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
          <div class="stat-card__label">订单总数</div>
          <div class="stat-card__value">{{ data.orderCount ?? 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">已交车数</div>
          <div class="stat-card__value">{{ data.deliveryCount ?? 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">成交总额（元）</div>
          <div class="stat-card__value">{{ data.dealAmount ?? '0.00' }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">定金总额（元）</div>
          <div class="stat-card__value">{{ data.depositAmount ?? '0.00' }}</div>
        </div>
      </div>

      <!-- 月度趋势折线图 -->
      <div class="chart-card">
        <div class="chart-card__title">月度销量趋势</div>
        <div ref="trendRef" class="chart" style="height: 300px"></div>
      </div>

      <div class="chart-row">
        <!-- 品牌销量柱状图 -->
        <div class="chart-card chart-card--half">
          <div class="chart-card__title">按品牌销量</div>
          <div ref="brandRef" class="chart" style="height: 300px"></div>
        </div>
        <!-- 车型销量饼图 -->
        <div class="chart-card chart-card--half">
          <div class="chart-card__title">车型销量占比</div>
          <div ref="modelRef" class="chart" style="height: 300px"></div>
        </div>
      </div>

      <!-- 按销售顾问表格 -->
      <div class="table-card" style="padding: 16px">
        <div class="chart-card__title">按销售顾问</div>
        <el-table :data="data.byStaff || []" border stripe>
          <el-table-column prop="name" label="销售顾问" />
          <el-table-column prop="value" label="销量" width="120" align="center" />
          <el-table-column prop="amount" label="销售额（元）" width="160" align="right" />
        </el-table>
      </div>
    </template>

    <!-- 常用功能快捷入口（其余角色） -->
    <template v-else>
      <div class="dashboard__section-title">常用功能</div>
      <div class="dashboard__grid">
        <el-card
          v-for="item in visibleEntries"
          :key="item.title"
          shadow="hover"
          class="dashboard__entry"
          @click="go(item.to)"
        >
          <div class="dashboard__entry-body">
            <el-icon class="dashboard__entry-icon"><component :is="item.icon" /></el-icon>
            <div>
              <div class="dashboard__entry-title">{{ item.title }}</div>
              <div class="dashboard__entry-desc text-muted">{{ item.desc }}</div>
            </div>
          </div>
        </el-card>
      </div>

      <!-- 进度说明 -->
      <el-card shadow="never" class="dashboard__note">
        <template #header>
          <span class="dashboard__note-title">系统进度说明</span>
        </template>
        <ul class="dashboard__note-list">
          <li><el-tag type="success" size="small">已上线</el-tag> 登录认证、个人中心 / 修改密码</li>
          <li>
            <el-tag type="success" size="small">已上线</el-tag> 员工管理（新增 / 编辑 / 停用 / 调岗
            / 重置密码）
          </li>
          <li><el-tag type="success" size="small">已上线</el-tag> 品牌车型（增删改查、启停用）</li>
          <li>
            <el-tag type="info" size="small">开发中</el-tag>
            车辆档案、库存、客户、订单合同、回访、统计、消息中心
          </li>
        </ul>
      </el-card>
    </template>
  </div>
</template>

<script setup>
/**
 * 首页（登录后落点）。
 *
 * 角色差异化展示：
 * - ADMIN / FINANCE：欢迎区 + 销售统计面板（订单/交车/成交额/定金汇总 + 月度趋势、
 *   品牌/车型/销售顾问维度），销售统计权限与后端 @RequireRole 一致，避免越权调用；
 * - SALES / STOCK：欢迎区 + 常用功能快捷入口 + 进度说明（不请求统计接口）。
 */
import { computed, nextTick, onActivated, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Lock, User, UserFilled, Van, Search } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { useUserStore } from '@/store/user'
import { getSalesStatistics } from '@/api/statistics'
import { ROLE, ROLE_NAME } from '@/utils/constants'
import { CHART, CHART_PALETTE } from '@/utils/chartTheme'

const router = useRouter()
const userStore = useUserStore()

const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '-')

/** 是否展示销售统计（ADMIN / FINANCE） */
const canViewSales = computed(() => userStore.hasRole([ROLE.ADMIN, ROLE.FINANCE]))

// ---------- 快捷入口（非统计角色） ----------

const entries = [
  {
    title: '员工管理',
    desc: '员工账号、角色、停启用、重置密码',
    icon: UserFilled,
    to: '/system/employee',
    roles: [ROLE.ADMIN]
  },
  {
    title: '品牌车型',
    desc: '品牌与车型增删改查、启停用',
    icon: Van,
    to: '/system/basic',
    roles: []
  },
  {
    title: '修改密码',
    desc: '修改本人登录密码',
    icon: Lock,
    to: { path: '/profile', query: { tab: 'password' } },
    roles: []
  },
  { title: '个人中心', desc: '查看个人信息', icon: User, to: '/profile', roles: [] }
]

const visibleEntries = computed(() => entries.filter(item => userStore.hasRole(item.roles)))

function go(to) {
  router.push(to)
}

// ---------- 销售统计（ADMIN / FINANCE） ----------

const dateRange = ref([])
const data = reactive({})
const trendRef = ref(null)
const brandRef = ref(null)
const modelRef = ref(null)

let trendChart = null
let brandChart = null
let modelChart = null

function buildQuery() {
  return {
    startDate: dateRange.value?.[0] || '',
    endDate: dateRange.value?.[1] || ''
  }
}

async function loadData() {
  const res = await getSalesStatistics(buildQuery())
  Object.keys(data).forEach(k => delete data[k])
  Object.assign(data, res?.data || {})
  renderCharts()
  // 渲染后按当前容器尺寸重算：防异步回来时容器 0 宽高（keep-alive 切页竞态）
  nextTick(onResize)
}

function renderCharts() {
  renderTrend()
  renderBrand()
  renderModel()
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

function renderTrend() {
  trendChart = getChart(trendChart, trendRef.value)
  if (!trendChart) return
  const trend = data.monthlyTrend || []
  const GOLD = '#a6884a'
  trendChart.setOption(
    {
      tooltip: {
        trigger: 'axis',
        valueFormatter: v => `${v} 单`
      },
      grid: { left: 48, right: 24, top: 30, bottom: 30 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: trend.map(i => i.name),
        axisLine: { lineStyle: { color: '#E7E3D9' } },
        axisTick: { show: false },
        axisLabel: { color: '#8a8578' }
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        axisLabel: { color: '#8a8578' },
        splitLine: { lineStyle: { color: '#EFECE4' } }
      },
      series: [
        {
          name: '订单数',
          type: 'line',
          smooth: true,
          symbol: 'circle',
          symbolSize: 9,
          data: trend.map(i => i.value),
          lineStyle: { width: 3, color: GOLD },
          itemStyle: { color: GOLD, borderColor: '#fff', borderWidth: 2 },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: 'rgba(201,169,106,0.28)' },
                { offset: 1, color: 'rgba(201,169,106,0.02)' }
              ]
            }
          }
        }
      ]
    },
    true
  )
}

function renderBrand() {
  brandChart = getChart(brandChart, brandRef.value)
  if (!brandChart) return
  const brand = data.byBrand || []
  brandChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 30, bottom: 40 },
    xAxis: {
      type: 'category',
      data: brand.map(i => i.name),
      axisLabel: { rotate: 30, color: CHART.axisLabel },
      axisLine: { lineStyle: { color: CHART.axisLine } },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: CHART.axisLabel },
      splitLine: { lineStyle: { color: CHART.splitLine } }
    },
    series: [
      {
        name: '销量',
        type: 'bar',
        data: brand.map(i => i.value),
        barMaxWidth: 40,
        itemStyle: { color: CHART.gold, borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
}

function renderModel() {
  modelChart = getChart(modelChart, modelRef.value)
  if (!modelChart) return
  const model = data.byModel || []
  modelChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    color: CHART_PALETTE,
    series: [
      {
        type: 'pie',
        radius: ['40%', '65%'],
        data: model.map(i => ({ name: i.name, value: i.value })),
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { color: CHART.axisLabel }
      }
    ]
  })
}

function onResize() {
  trendChart?.resize()
  brandChart?.resize()
  modelChart?.resize()
}

onMounted(() => {
  if (canViewSales.value) loadData()
  window.addEventListener('resize', onResize)
})

// keep-alive 回到本页只触发 onActivated：重拉数据 + 重绘，解决切页后图表偶发空白
onActivated(() => {
  if (canViewSales.value) loadData()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  trendChart?.dispose()
  brandChart?.dispose()
  modelChart?.dispose()
  trendChart = null
  brandChart = null
  modelChart = null
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.dashboard {
  &__welcome {
    margin-bottom: 20px;
  }

  &__hello {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__title {
    font-size: 20px;
    font-weight: 600;
    color: #303133;
  }

  &__sub {
    margin-top: 6px;
    font-size: 13px;
  }

  &__section-title {
    margin: 8px 0 12px;
    font-size: 15px;
    font-weight: 600;
    color: #303133;
  }

  &__grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 16px;
  }

  &__entry {
    cursor: pointer;
  }

  &__entry-body {
    display: flex;
    gap: 12px;
    align-items: center;
  }

  &__entry-icon {
    flex-shrink: 0;
    font-size: 26px;
    color: $color-primary;
  }

  &__entry-title {
    font-size: 15px;
    font-weight: 600;
    color: #303133;
  }

  &__entry-desc {
    margin-top: 4px;
    font-size: 12px;
  }

  &__note {
    margin-top: 20px;
  }

  &__note-title {
    font-weight: 600;
  }

  &__note-list {
    margin: 0;
    padding-left: 0;
    list-style: none;

    li {
      display: flex;
      gap: 10px;
      align-items: center;
      padding: 8px 0;
      font-size: 13px;
      color: #606266;
      border-bottom: 1px dashed #ebeef5;

      &:last-child {
        border-bottom: none;
      }
    }
  }
}

// ---- 销售统计面板 ----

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
  margin-bottom: 16px;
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
}
</style>

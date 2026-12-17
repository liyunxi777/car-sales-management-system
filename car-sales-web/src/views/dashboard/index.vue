<template>
  <div class="page-container dashboard">
    <!-- 欢迎区 -->
    <el-card shadow="never" class="dashboard__welcome">
      <div class="dashboard__hello">
        <div>
          <div class="dashboard__title">欢迎回来，{{ userStore.userName || '同事' }}</div>
          <div class="dashboard__sub">
            {{ roleLabel }} · 账号 {{ userStore.userInfo?.account || '-' }} · {{ todayLabel }}
          </div>
        </div>
        <el-tag type="primary" size="large">{{ roleLabel }}</el-tag>
      </div>
    </el-card>

    <!-- 今日工作台（SALES / STOCK / ADMIN，FINANCE 不提供） -->
    <section v-if="showWorkbench" class="workbench">
      <div class="workbench__head">
        <div class="workbench__title">今日工作台</div>
        <div class="workbench__hint">{{ roleHint }}</div>
        <span v-if="refreshError" class="workbench__refresh-error">
          刷新失败，显示上次数据
          <el-button link type="primary" @click="loadWorkbench">重试</el-button>
        </span>
      </div>

      <!-- 加载态：与真实卡片同尺寸的骨架，避免布局跳动 -->
      <div v-if="loadingWork" class="work-grid" aria-busy="true">
        <div v-for="n in skeletonCount" :key="n" class="work-card">
          <el-skeleton animated>
            <template #template>
              <div class="work-card__top">
                <el-skeleton-item variant="rect" class="work-card__icon" />
              </div>
              <el-skeleton-item variant="text" style="width: 56%; margin-top: 14px" />
              <el-skeleton-item variant="h1" style="width: 42%; margin-top: 12px" />
              <el-skeleton-item variant="text" style="width: 78%; margin-top: 12px" />
            </template>
          </el-skeleton>
        </div>
      </div>

      <!-- 失败态：整块失败 + 重试，不影响欢迎区与快捷入口 -->
      <div v-else-if="loadError" class="work-card workbench__state">
        <div class="state-block">
          <el-icon class="state-block__icon"><WarningFilled /></el-icon>
          <div class="state-block__title">数据加载失败</div>
          <div class="state-block__desc">工作台数据未能加载，请检查网络后重试</div>
          <div class="state-block__actions">
            <el-button type="primary" :icon="Refresh" :loading="loadingWork" @click="loadWorkbench">
              重试
            </el-button>
          </div>
        </div>
      </div>

      <!-- 成功态 -->
      <div v-else class="work-grid">
        <template v-for="card in cards" :key="card.key">
          <!-- 分组卡：我的订单（草稿 / 待审核 / 已审核 / 已完成） -->
          <div v-if="card.type === 'group'" class="work-card work-card--group">
            <div class="work-card__top">
              <span class="work-card__icon">
                <el-icon><component :is="card.icon" /></el-icon>
              </span>
            </div>
            <div class="work-card__label">{{ card.label }}</div>
            <div class="order-grid">
              <router-link
                v-for="item in card.items"
                :key="item.key"
                :to="orderLink(item.key)"
                class="order-cell"
                :class="{ 'order-cell--danger': item.danger && item.value > 0 }"
              >
                <span class="order-cell__value">{{ item.value }}</span>
                <span class="order-cell__label">{{ item.label }}</span>
              </router-link>
            </div>
            <div class="work-card__foot">{{ card.hint }}</div>
          </div>

          <template v-else>
            <!-- 单卡失败：数值显示「—」，脚注可点击只重试该卡 -->
            <div
              v-if="card.failed"
              class="work-card work-card--failed"
              role="button"
              tabindex="0"
              @click="retryCard(card)"
              @keydown.enter.prevent="retryCard(card)"
              @keydown.space.prevent="retryCard(card)"
            >
              <div class="work-card__top">
                <span class="work-card__icon">
                  <el-icon><component :is="card.icon" /></el-icon>
                </span>
              </div>
              <div class="work-card__label">{{ card.label }}</div>
              <div class="work-card__value">—</div>
              <div class="work-card__foot work-card__foot--link">加载失败，点击重试</div>
            </div>

            <!-- 单指标卡 -->
            <router-link
              v-else
              :to="card.to"
              class="work-card"
              :class="{ 'work-card--danger': card.danger && card.value > 0 }"
              :aria-label="`${card.label} ${card.value} ${card.unit}`"
            >
              <div class="work-card__top">
                <span class="work-card__icon">
                  <el-icon><component :is="card.icon" /></el-icon>
                </span>
                <span
                  v-if="card.danger && card.value > 0"
                  class="work-card__dot"
                  aria-hidden="true"
                ></span>
              </div>
              <div class="work-card__label">{{ card.label }}</div>
              <div class="work-card__value">
                {{ card.isMoney ? formatMoney(card.value) : card.value
                }}<span class="work-card__unit">{{ card.unit }}</span>
              </div>
              <div class="work-card__foot">
                {{ card.value > 0 ? card.positiveHint : card.zeroHint }}
              </div>
            </router-link>
          </template>
        </template>
      </div>

      <!-- 快捷操作：角色化按钮行（修改密码 / 个人中心在右上角用户下拉，不重复） -->
      <div v-if="quickLinks.length" class="quick-links">
        <el-button
          v-for="link in quickLinks"
          :key="link.label"
          :icon="link.icon"
          @click="router.push(link.to)"
        >
          {{ link.label }}
        </el-button>
      </div>
    </section>

    <!-- 经营概览（ADMIN / FINANCE，与后端 @RequireRole 一致） -->
    <template v-if="canViewSales">
      <div v-if="showWorkbench" class="dashboard__section-title">经营概览</div>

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

      <!-- 汇总卡片（加载时同高骨架；失败且无数据时显示 —） -->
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
            <div class="stat-card__label">订单总数</div>
            <div class="stat-card__value">{{ cardValue('orderCount', 0) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-card__label">已交车数</div>
            <div class="stat-card__value">{{ cardValue('deliveryCount', 0) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-card__label">成交总额（元）</div>
            <div class="stat-card__value">{{ cardValue('dealAmount', '0.00') }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-card__label">定金总额（元）</div>
            <div class="stat-card__value">{{ cardValue('depositAmount', '0.00') }}</div>
          </div>
        </template>
      </div>

      <!-- 月度趋势折线图 -->
      <div class="chart-card">
        <div class="chart-card__title">月度销量趋势</div>
        <div class="chart-box" style="height: 300px">
          <div ref="trendRef" class="chart" style="height: 300px"></div>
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
          <div v-else-if="!hasTrend" class="chart-overlay">
            <div class="chart-state">
              <el-empty :image-size="70" description="暂无统计数据" />
              <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
            </div>
          </div>
        </div>
      </div>

      <div class="chart-row">
        <!-- 品牌销量柱状图 -->
        <div class="chart-card chart-card--half">
          <div class="chart-card__title">按品牌销量</div>
          <div class="chart-box" style="height: 300px">
            <div ref="brandRef" class="chart" style="height: 300px"></div>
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
            <div v-else-if="!hasBrand" class="chart-overlay">
              <div class="chart-state">
                <el-empty :image-size="70" description="暂无统计数据" />
                <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
              </div>
            </div>
          </div>
        </div>
        <!-- 车型销量饼图 -->
        <div class="chart-card chart-card--half">
          <div class="chart-card__title">车型销量占比</div>
          <div class="chart-box" style="height: 300px">
            <div ref="modelRef" class="chart" style="height: 300px"></div>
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
            <div v-else-if="!hasModel" class="chart-overlay">
              <div class="chart-state">
                <el-empty :image-size="70" description="暂无统计数据" />
                <p class="chart-state__desc">当前时间范围内没有可分析的数据</p>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 按销售顾问表格 -->
      <div class="table-card" style="padding: 16px">
        <div class="chart-card__title">按销售顾问</div>
        <el-table :data="data.byStaff || []" border stripe>
          <template #empty>
            <div v-if="statError" class="state-block">
              <div class="state-block__title">图表加载失败</div>
              <el-button size="small" @click="loadData">重试</el-button>
            </div>
            <el-empty v-else description="暂无统计数据" :image-size="60" />
          </template>
          <el-table-column prop="name" label="销售顾问" />
          <el-table-column prop="value" label="销量" width="120" align="center" />
          <el-table-column prop="amount" label="销售额（元）" width="160" align="right" />
        </el-table>
      </div>
    </template>
  </div>
</template>

<script setup>
/**
 * 首页（登录后落点）。
 *
 * 角色差异化展示：
 * - SALES / STOCK / ADMIN：欢迎区 + 「今日工作台」（需要今天行动的待办）+ 角色化快捷操作；
 * - ADMIN / FINANCE：欢迎区下方为「经营概览」（周期业绩与图表），ADMIN 顺序为工作台在上、概览在下，
 *   FINANCE 无工作台，直接进入统计面板；
 * - 工作台数据来自 GET /api/dashboard/workbench：按角色返回可见指标，不可见字段为 null，
 *   前端据此不渲染该卡（不把「不可见」显示成 0），真实 0 正常显示 0。
 */
import { computed, nextTick, onActivated, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  AlarmClock,
  Bell,
  ChatDotRound,
  CircleCheck,
  Clock,
  DataAnalysis,
  Document,
  DocumentAdd,
  Money,
  Plus,
  Refresh,
  Search,
  Stamp,
  Tickets,
  TrendCharts,
  User,
  UserFilled,
  Van,
  Warning,
  WarningFilled
} from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { useUserStore } from '@/store/user'
import { getSalesStatistics, getStockStatistics } from '@/api/statistics'
import { getWorkbench } from '@/api/dashboard'
import { formatMoney } from '@/utils'
import { ROLE, ROLE_NAME } from '@/utils/constants'
import { CHART, CHART_PALETTE } from '@/utils/chartTheme'

const router = useRouter()
const userStore = useUserStore()

const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '-')
const todayLabel = (() => {
  const week = ['日', '一', '二', '三', '四', '五', '六']
  const now = new Date()
  return `${now.getMonth() + 1}月${now.getDate()}日 周${week[now.getDay()]}`
})()

/** 是否展示销售统计（ADMIN / FINANCE） */
const canViewSales = computed(() => userStore.hasRole([ROLE.ADMIN, ROLE.FINANCE]))

// ---------- 工作台：指标元数据 ----------

/** 工作台卡片通用配置：单位、图标、跳转、0 值/非 0 脚注 */
const WORK_CARD_META = {
  followToday: {
    label: '今日待跟进',
    unit: '人',
    icon: AlarmClock,
    to: { path: '/customer/list', query: { followDue: 'TODAY' } },
    zeroHint: '今日暂无待跟进客户',
    positiveHint: '按计划联系，避免遗漏'
  },
  followOverdue: {
    label: '逾期跟进',
    unit: '人',
    icon: Clock,
    danger: true,
    to: { path: '/customer/list', query: { followDue: 'OVERDUE' } },
    zeroHint: '跟进节奏良好',
    positiveHint: '优先处理，逾期越久流失风险越高'
  },
  customerTotal: {
    label: '我的客户',
    unit: '人',
    icon: User,
    to: '/customer/list',
    zeroHint: '还没有客户，先录入第一位',
    positiveHint: '全部归属我的客户'
  },
  orderDraft: {
    label: '草稿订单',
    unit: '单',
    icon: DocumentAdd,
    to: { path: '/order/list', query: { status: 1 } },
    zeroHint: '暂无草稿订单',
    positiveHint: '完善后提交审核'
  },
  orderPending: {
    label: '待审核订单',
    unit: '单',
    icon: Stamp,
    danger: true,
    to: '/order/audit',
    zeroHint: '暂无待审核订单',
    positiveHint: '请及时审核，避免销售顾问等待'
  },
  orderAudited: {
    label: '已审核订单',
    unit: '单',
    icon: CircleCheck,
    to: { path: '/order/list', query: { status: 3 } },
    zeroHint: '暂无已审核订单',
    positiveHint: '等待财务确认收款'
  },
  orderCompleted: {
    label: '已完成订单',
    unit: '单',
    icon: Money,
    to: { path: '/order/list', query: { status: 4 } },
    zeroHint: '暂无已完成订单',
    positiveHint: '可跟进交车与售后回访'
  },
  vehicleInStock: {
    label: '在库车辆',
    unit: '辆',
    icon: Van,
    to: '/vehicle/stock',
    zeroHint: '暂无在库车辆',
    positiveHint: '可售车源，注意库存水位'
  },
  vehicleReserved: {
    label: '已预定车辆',
    unit: '辆',
    icon: Tickets,
    to: '/vehicle/list',
    zeroHint: '暂无已预定车辆',
    positiveHint: '收款确认后转为已售'
  },
  alertUnhandled: {
    label: '未处理预警',
    unit: '条',
    icon: Warning,
    danger: true,
    to: '/stock/alert',
    zeroHint: '库存状态正常',
    positiveHint: '库存低于或高于阈值，请及时处理'
  },
  // STOCK 专属：来自库存统计接口（与工作台聚合接口分开请求，失败只影响这两张卡）
  stockValue: {
    label: '库存总值',
    unit: '元',
    icon: Money,
    to: '/statistics/stock',
    zeroHint: '暂无库存金额',
    positiveHint: '按销售价估算的在库总值',
    isMoney: true
  },
  alertModelCount: {
    label: '预警车型',
    unit: '款',
    icon: Warning,
    to: '/statistics/stock',
    zeroHint: '暂无预警车型',
    positiveHint: '低于或高于阈值的预警车型'
  }
}

/** 工作台展示哪些角色 */
const WORKBENCH_ROLES = [ROLE.SALES, ROLE.STOCK, ROLE.ADMIN]

/** 角色提示语（12px，说明本角色今天先做什么） */
const ROLE_HINT = {
  [ROLE.SALES]: '先处理逾期与今日待跟进，再推进订单。',
  [ROLE.STOCK]: '关注库存水位与预警，保证可售车辆充足。',
  [ROLE.ADMIN]: '先处理待审核订单与库存预警，再查看经营数据。'
}

/** 订单状态码：分组卡与单卡跳转共用 */
const ORDER_STATUS = { orderDraft: 1, orderPending: 2, orderAudited: 3, orderCompleted: 4 }

/** 订单分组卡内的状态顺序 */
const ORDER_GROUP_KEYS = ['orderDraft', 'orderPending', 'orderAudited', 'orderCompleted']

/**
 * 各角色卡片配置（顺序即展示顺序）。
 * SALES 的第 4 张为「我的订单」分组卡，把 4 个订单状态并列展示，
 * 避免用「草稿+待审核+已审核+已完成」拼一个后端并未提供的总数（会漏掉已取消订单）。
 */
const ROLE_CARDS = {
  [ROLE.SALES]: [
    { key: 'followToday' },
    { key: 'followOverdue' },
    { key: 'customerTotal' },
    { key: 'orders', type: 'group' }
  ],
  // 界面规格 §2.3：在库车辆 / 库存总值 / 待处理预警 / 预警车型
  [ROLE.STOCK]: [
    { key: 'vehicleInStock' },
    { key: 'stockValue' },
    { key: 'alertUnhandled' },
    { key: 'alertModelCount' }
  ],
  // 界面规格 §2.3：待审核订单 / 待处理预警 / 在库车辆 / 客户总量
  [ROLE.ADMIN]: [
    { key: 'orderPending' },
    { key: 'alertUnhandled' },
    { key: 'vehicleInStock' },
    { key: 'customerTotal', label: '客户总量', positiveHint: '客户档案总量' }
  ]
}

const showWorkbench = computed(() => WORKBENCH_ROLES.includes(userStore.role))
const roleHint = computed(() => ROLE_HINT[userStore.role] || '')
const skeletonCount = computed(() => (ROLE_CARDS[userStore.role] || []).length)

/** 订单状态跳转：待审核且为管理员时进入审核页，其余进订单列表按状态筛选 */
function orderLink(key) {
  if (key === 'orderPending' && userStore.isAdmin) return '/order/audit'
  return { path: '/order/list', query: { status: ORDER_STATUS[key] } }
}

// ---------- 工作台：数据加载 ----------

const workData = ref(null)
const loadingWork = ref(false)
const loadError = ref(false)
const refreshError = ref(false)

// STOCK 两张卡依赖库存统计接口：单独请求，失败只标记这两张卡
const stockStats = ref(null)
const stockStatsError = ref(false)

/** 是否首次进入（keep-alive 下 onActivated 首次与 onMounted 同时触发，避免重复请求） */
let activated = false

async function loadStockStats() {
  stockStatsError.value = false
  try {
    const res = await getStockStatistics()
    stockStats.value = res?.data || {}
    return true
  } catch {
    stockStats.value = null
    stockStatsError.value = true
    return false
  }
}

async function loadWorkbench() {
  if (!showWorkbench.value) return
  if (!workData.value) {
    loadingWork.value = true
    loadError.value = false
  }
  refreshError.value = false
  try {
    const [res] = await Promise.all([
      getWorkbench(),
      userStore.role === ROLE.STOCK ? loadStockStats() : Promise.resolve()
    ])
    workData.value = res?.data || {}
    loadError.value = false
  } catch {
    // 首屏失败 → 整块错误态；刷新失败 → 保留上次数据并提示
    if (workData.value) refreshError.value = true
    else loadError.value = true
  } finally {
    loadingWork.value = false
  }
}

/** 单卡重试：STOCK 统计卡只重试库存统计，其余重新拉工作台 */
async function retryCard(card) {
  if (card.key === 'stockValue' || card.key === 'alertModelCount') {
    await loadStockStats()
  } else {
    await loadWorkbench()
  }
}

/** 工作台卡片：不可见（null）的指标不渲染；真实 0 保留；不可见卡片不显示 0 */
const cards = computed(() => {
  if (!workData.value) return []
  const result = []
  const configs = ROLE_CARDS[userStore.role] || []
  configs.forEach(config => {
    if (config.type === 'group') {
      const items = ORDER_GROUP_KEYS.map(key => ({
        key,
        ...WORK_CARD_META[key],
        value: workData.value[key]
      }))
        .filter(item => item.value !== null && item.value !== undefined)
        .map(item => ({ ...item, value: Number(item.value) }))
      if (items.length) {
        result.push({
          key: 'orders',
          type: 'group',
          label: '我的订单',
          icon: Document,
          hint: '点击状态查看对应订单',
          items
        })
      }
      return
    }
    const meta = WORK_CARD_META[config.key]
    if (config.key === 'stockValue' || config.key === 'alertModelCount') {
      // 库存统计请求失败或未返回：该卡数值显示「—」，脚注变为可点击重试
      const failed = stockStatsError.value || !stockStats.value
      const raw =
        config.key === 'stockValue'
          ? stockStats.value?.totalStockValue
          : stockStats.value?.alertCount
      result.push({
        ...meta,
        ...config,
        failed,
        value: failed ? '—' : Number(raw ?? 0)
      })
      return
    }
    const raw = workData.value[config.key]
    if (raw === null || raw === undefined) return
    result.push({ ...meta, ...config, value: Number(raw) })
  })
  return result
})

// ---------- 快捷操作（角色化按钮行） ----------

const QUICK_LINKS = {
  [ROLE.SALES]: [
    { label: '新增客户', icon: Plus, to: { path: '/customer/list', query: { action: 'create' } } },
    {
      label: '新建订单',
      icon: DocumentAdd,
      to: { path: '/order/list', query: { action: 'create' } }
    },
    { label: '跟进记录', icon: ChatDotRound, to: '/customer/follow-up' },
    { label: '消息中心', icon: Bell, to: '/messages' }
  ],
  [ROLE.STOCK]: [
    { label: '车辆档案', icon: Van, to: '/vehicle/list' },
    { label: '库存预警', icon: Warning, to: '/stock/alert' },
    { label: '库存统计', icon: TrendCharts, to: '/statistics/stock' },
    { label: '消息中心', icon: Bell, to: '/messages' }
  ],
  [ROLE.ADMIN]: [
    { label: '订单审核', icon: Stamp, to: '/order/audit' },
    { label: '库存预警', icon: Warning, to: '/stock/alert' },
    { label: '员工管理', icon: UserFilled, to: '/system/employee' },
    { label: '客户统计', icon: DataAnalysis, to: '/statistics/customer' }
  ]
}

const quickLinks = computed(() => QUICK_LINKS[userStore.role] || [])

// ---------- 销售统计（ADMIN / FINANCE） ----------

const dateRange = ref([])
const data = reactive({})
const trendRef = ref(null)
const brandRef = ref(null)
const modelRef = ref(null)

// 图表三态（界面规格 §6.3）：首次加载骨架 / 失败重试 / 无数据空态（不留空坐标轴）
const statLoading = ref(false)
const statLoaded = ref(false)
const statError = ref(false)

let trendChart = null
let brandChart = null
let modelChart = null

function buildQuery() {
  return {
    startDate: dateRange.value?.[0] || '',
    endDate: dateRange.value?.[1] || ''
  }
}

/** 无数据判定：数组为空或所有数值为 0 都算空态，不用 0 值图表冒充有数据 */
function hasPositiveValue(list) {
  return Array.isArray(list) && list.some(item => Number(item?.value) > 0)
}

const hasTrend = computed(() => hasPositiveValue(data.monthlyTrend))
const hasBrand = computed(() => hasPositiveValue(data.byBrand))
const hasModel = computed(() => hasPositiveValue(data.byModel))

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
    const res = await getSalesStatistics(buildQuery())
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
  const trend = data.monthlyTrend || []
  if (!hasPositiveValue(trend)) {
    trendChart?.clear()
    return
  }
  trendChart = getChart(trendChart, trendRef.value)
  if (!trendChart) return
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
  const brand = data.byBrand || []
  if (!hasPositiveValue(brand)) {
    brandChart?.clear()
    return
  }
  brandChart = getChart(brandChart, brandRef.value)
  if (!brandChart) return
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
  const model = data.byModel || []
  if (!hasPositiveValue(model)) {
    modelChart?.clear()
    return
  }
  modelChart = getChart(modelChart, modelRef.value)
  if (!modelChart) return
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
  loadWorkbench()
  window.addEventListener('resize', onResize)
})

// keep-alive 回到本页只触发 onActivated：重拉工作台与统计，解决待办数量滞后
onActivated(() => {
  if (!activated) {
    activated = true
    return
  }
  if (canViewSales.value) loadData()
  loadWorkbench()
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
    color: $ink;
  }

  &__sub {
    margin-top: 6px;
    font-size: 13px;
    color: $ink-2;
  }

  &__section-title {
    margin: 24px 0 12px;
    font-size: 16px;
    font-weight: 600;
    color: $ink;
  }
}

// ---- 今日工作台 ----

.workbench {
  margin-bottom: 8px;

  &__head {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: baseline;
    margin-bottom: 12px;
  }

  &__title {
    font-size: 16px;
    font-weight: 600;
    color: $ink;
  }

  &__hint {
    font-size: 12px;
    color: $ink-2;
  }

  &__refresh-error {
    display: inline-flex;
    gap: 4px;
    align-items: center;
    margin-left: auto;
    font-size: 12px;
    color: $warning-text;
  }

  // 失败态也占一张卡的位置，保持区块节奏一致
  &__state {
    max-width: 420px;
  }
}

.work-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
}

.work-card {
  display: block;
  padding: 18px 20px;
  color: inherit;
  background-color: $card;
  border: 1px solid $line;
  border-radius: $radius;
  box-shadow: $shadow;
  transition:
    transform 0.2s ease,
    border-color 0.2s ease,
    box-shadow 0.2s ease;

  &:focus-visible {
    outline: 2px solid rgba(166, 136, 74, 0.45);
    outline-offset: 2px;
  }

  &__top {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
  }

  &__icon {
    display: inline-flex;
    flex-shrink: 0;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    font-size: 18px;
    color: $gold-deep;
    background-color: rgba(201, 169, 106, 0.12);
    border-radius: $radius;
  }

  &__dot {
    width: 6px;
    height: 6px;
    background-color: $color-danger;
    border-radius: 50%;
  }

  &__label {
    margin-top: 12px;
    font-size: 13px;
    color: $ink-2;
  }

  &__value {
    margin-top: 4px;
    font-size: 30px;
    font-weight: 700;
    line-height: 1.15;
    color: $ink;
    font-variant-numeric: tabular-nums;
  }

  &__unit {
    margin-left: 4px;
    font-size: 12px;
    font-weight: 400;
    color: $muted;
  }

  &__foot {
    margin-top: 10px;
    font-size: 12px;
    line-height: 1.5;
    color: $ink-2;

    &--link {
      color: $danger-text;
      text-decoration: underline;
      text-underline-offset: 2px;
    }
  }

  // 逾期跟进 / 未处理预警 / 待审核订单：数值 > 0 时用安全红
  &--danger &__value {
    color: $danger-text;
  }

  // 单卡失败：数值 — + 可点击重试（只重试该卡）
  &--failed {
    cursor: pointer;

    &:hover,
    &:focus-visible {
      border-color: rgba(201, 169, 106, 0.55);
    }

    &:focus-visible {
      outline: 2px solid rgba(166, 136, 74, 0.45);
      outline-offset: 2px;
    }
  }
}

// 只有可点击的卡片（router-link）才做上浮反馈，骨架与失败态不误导
a.work-card:hover {
  border-color: rgba(201, 169, 106, 0.55);
  box-shadow: 0 8px 24px rgba(30, 32, 27, 0.08);
  transform: translateY(-2px);
}

// 我的订单分组卡：4 个状态并列，避免拼一个后端未提供的总数
.order-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px 12px;
  margin-top: 10px;
}

.order-cell {
  display: flex;
  flex-direction: column;
  padding: 6px 8px;
  border: 1px solid $line-soft;
  border-radius: $radius;
  transition:
    border-color 0.2s ease,
    background-color 0.2s ease;

  &:hover {
    background-color: $paper-2;
    border-color: rgba(201, 169, 106, 0.55);
  }

  &:focus-visible {
    outline: 2px solid rgba(166, 136, 74, 0.45);
    outline-offset: 2px;
  }

  &__value {
    font-size: 18px;
    font-weight: 700;
    color: $ink;
    font-variant-numeric: tabular-nums;
  }

  &__label {
    margin-top: 2px;
    font-size: 12px;
    color: $ink-2;
  }

  &--danger &__value {
    color: $danger-text;
  }
}

.quick-links {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 16px;

  :deep(.el-button) {
    height: 32px;
    padding: 0 14px;
    border-radius: $radius;

    &:hover {
      border-color: $gold;
      color: $gold-deep;
    }
  }
}

@media (prefers-reduced-motion: reduce) {
  .work-card,
  .order-cell {
    transition: none;

    &:hover {
      transform: none;
    }
  }
}

// ---- 经营概览 ----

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
  margin-bottom: 16px;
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

// 图表容器与三态遮罩（骨架 / 失败重试 / 无数据空态）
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

  &--skeleton {
    background-color: $card;
  }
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

.chart-row {
  display: flex;
  gap: 16px;
}
</style>

<template>
  <div class="page-container">
    <!-- 消息落地提示（界面规格 §7.4）：fromMsg/msgTitle 来自消息跳转；modelId 保留筛选与行高亮 -->
    <div v-if="fromMsgVisible" class="from-msg" role="status">
      <el-icon class="from-msg__icon"><Bell /></el-icon>
      <div class="from-msg__body">
        <div class="from-msg__main">
          <span class="from-msg__label">来自库存预警消息</span>
          <span v-if="msgTitle" class="from-msg__title">· {{ msgTitle }}</span>
        </div>
        <div v-if="fromMsgSub" class="from-msg__sub">{{ fromMsgSub }}</div>
      </div>
      <div class="from-msg__actions">
        <el-button link type="primary" @click="goMessageCenter">查看消息中心</el-button>
        <button
          type="button"
          class="from-msg__close"
          aria-label="关闭消息提示"
          @click="closeFromMsg"
        >
          <el-icon><Close /></el-icon>
        </button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="处理状态">
          <el-select
            v-model="query.handleStatus"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="onFilterChange"
          >
            <el-option
              v-for="item in handleStatusOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="预警类型">
          <el-select
            v-model="query.alertType"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="onFilterChange"
          >
            <el-option
              v-for="item in alertTypeOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="doSearch">查询</el-button>
          <el-button :icon="Refresh" @click="resetAll">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="tableData"
        border
        stripe
        :row-class-name="rowClassName"
      >
        <el-table-column label="品牌 / 车型" min-width="160">
          <template #default="{ row }">
            {{ row.brandName || '-' }} {{ row.modelName || '' }}
          </template>
        </el-table-column>
        <el-table-column label="预警类型" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.alertType === 1 ? 'danger' : 'warning'">
              {{ row.alertTypeName || row.alertType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="currentStock" label="在库数" width="90" align="center" />
        <el-table-column prop="thresholdValue" label="阈值" width="90" align="center" />
        <el-table-column label="处理状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.handleStatus === 1 ? 'danger' : 'success'">
              {{ row.handleStatusName || row.handleStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="触发时间" width="170">
          <template #default="{ row }">{{ formatDate(row.alertTime, true) }}</template>
        </el-table-column>
        <el-table-column label="处理人" width="110">
          <template #default="{ row }">{{ row.handledByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-permission="[ROLE.ADMIN, ROLE.STOCK]"
              link
              type="primary"
              :disabled="row.handleStatus !== 1"
              @click="handle(row)"
            >
              标记已处理
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合筛选条件的预警' : '暂无库存预警'"
            :description="
              hasFilter ? '试试调整处理状态或预警类型' : '库存低于或高于阈值时会自动提醒'
            "
            error-desc="库存预警列表加载失败，请检查网络后重试"
            @retry="doSearch"
          >
            <el-button v-if="hasFilter" @click="resetAll">清空筛选</el-button>
            <el-button v-else @click="router.push('/vehicle/stock')">查看库存</el-button>
          </ListState>
        </template>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="pagination.total"
          :page-sizes="pagination.pageSizes"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 库存预警页（需求 5.4，FR-4.4）。
 * 权限：查询四角色；标记已处理 ADMIN、STOCK（后端双重校验）。
 * 消息落地：`/stock/alert?modelId=&fromMsg=1&msgTitle=`（BizType.VEHICLE_MODEL）进入时：
 * - 顶部显示「来自消息」提示条（关闭只去掉 fromMsg/msgId/msgTitle，保留 modelId）；
 * - 服务端按 modelId 过滤当前预警（接口契约 05），命中行加 row--msg-target 高亮并滚动定位。
 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, Close, Refresh, Search } from '@element-plus/icons-vue'
import { pageStockAlerts, handleStockAlert } from '@/api/vehicle'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { formatDate, pickQuery } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const route = useRoute()
const router = useRouter()
const { options: alertTypeOptions } = useDict(DICT_CODE.ALERT_TYPE)
const { options: handleStatusOptions } = useDict(DICT_CODE.ALERT_HANDLE_STATUS)

const {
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
  handleSizeChange
} = usePagination(pageStockAlerts, { handleStatus: '', alertType: '', modelId: '' })

// ---------------- 消息落地：fromMsg / msgTitle / modelId ----------------
const tableRef = ref(null)
/** 当前生效的消息关联车型 ID（非空时按车型筛选并高亮命中行） */
const fromModelId = ref('')
const fromMsgDismissed = ref(false)

const fromMsgVisible = computed(() => route.query.fromMsg === '1' && !fromMsgDismissed.value)
const msgTitle = computed(() => {
  const raw = route.query.msgTitle
  return (Array.isArray(raw) ? raw[0] : raw) || ''
})

const matchedRow = computed(() =>
  fromModelId.value ? tableData.value.find(row => String(row.modelId) === fromModelId.value) : null
)

const fromMsgSub = computed(() => {
  if (!fromModelId.value) return ''
  const hit = matchedRow.value
  return hit
    ? `已为你定位到车型：${hit.brandName || ''} ${hit.modelName || ''}`.trim()
    : '相关车型不在当前页，可调整筛选查看全部'
})

const hasFilter = computed(() => query.handleStatus !== '' || query.alertType !== '')

function applyRouteQuery() {
  const { modelId } = pickQuery(route.query, ['modelId'])
  fromModelId.value = modelId === undefined ? '' : String(modelId)
  query.modelId = modelId === undefined ? '' : modelId
}

/** 消息跳转后定位：给匹配车型的行加高亮类，并滚动到可视区域 */
function rowClassName({ row }) {
  if (!fromModelId.value) return ''
  return String(row.modelId) === fromModelId.value ? 'row--msg-target' : ''
}

async function scrollToTargetRow() {
  if (!fromModelId.value) return
  await nextTick()
  const tr = tableRef.value?.$el?.querySelector('tr.row--msg-target')
  tr?.scrollIntoView({ block: 'nearest' })
}

async function reloadAndLocate() {
  await load()
  scrollToTargetRow()
}

/** 关闭提示条：只去掉消息参数，保留 modelId 与高亮（界面规格 §7.4） */
function closeFromMsg() {
  fromMsgDismissed.value = true
  const next = { ...route.query }
  ;['fromMsg', 'msgId', 'msgTitle'].forEach(key => delete next[key])
  router.replace({ path: route.path, query: next })
}

function goMessageCenter() {
  router.push('/messages')
}

function onFilterChange() {
  search().then(scrollToTargetRow)
}

function doSearch() {
  pagination.pageNum = 1
  load().then(scrollToTargetRow)
}

/** 重置筛选：同时撤掉消息落地带来的车型条件与消息参数 */
function resetAll() {
  fromModelId.value = ''
  query.modelId = ''
  fromMsgDismissed.value = true
  const next = { ...route.query }
  ;['modelId', 'fromMsg', 'msgId', 'msgTitle'].forEach(key => delete next[key])
  router.replace({ path: route.path, query: next })
  reset()
}

async function handle(row) {
  try {
    await confirmRun(
      `确认将该预警（${row.brandName} ${row.modelName}，${row.alertTypeName}）标记为已处理？`,
      async () => {
        await handleStockAlert(row.id)
        notify.success('已标记处理')
        await reloadAndLocate()
      },
      { title: '处理预警' }
    )
  } catch {
    // 拦截器已提示（如 4016 已处理）
  }
}

onMounted(async () => {
  applyRouteQuery()
  await reloadAndLocate()
})

// 同一页面内再次点击另一条预警消息（仅 query 变化）时按新车型重新筛选
watch(
  () => route.query.modelId,
  value => {
    const next = value === undefined ? '' : String(value)
    if (next === fromModelId.value) return
    applyRouteQuery()
    pagination.pageNum = 1
    reloadAndLocate()
  }
)

// 新的消息进入时重新展示提示条
watch(
  () => route.query.msgId,
  () => {
    if (route.query.fromMsg === '1') fromMsgDismissed.value = false
  }
)
</script>

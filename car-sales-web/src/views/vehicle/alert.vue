<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="处理状态">
          <el-select
            v-model="query.handleStatus"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="search"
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
            @change="search"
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
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="resetAll">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 消息落地提示：从库存预警消息进入时说明当前按车型筛选 -->
    <div v-if="fromModelId" class="alert-source">
      <el-tag type="warning" size="small" effect="plain">来自消息</el-tag>
      <span class="alert-source__text">已按车型「{{ modelLabel }}」筛选库存预警</span>
      <el-button link type="primary" class="alert-source__clear" @click="clearModelFilter">
        查看全部预警
      </el-button>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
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
 * 消息落地：`/stock/alert?modelId=`（BizType.VEHICLE_MODEL）进入时按车型筛选并给出提示条。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import { pageStockAlerts, handleStockAlert } from '@/api/vehicle'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { formatDate, pickQuery } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'

const { options: alertTypeOptions } = useDict(DICT_CODE.ALERT_TYPE)
const { options: handleStatusOptions } = useDict(DICT_CODE.ALERT_HANDLE_STATUS)

const {
  tableData,
  loading,
  query,
  pagination,
  load,
  search,
  reset,
  handlePageChange,
  handleSizeChange
} = usePagination(pageStockAlerts, { handleStatus: '', alertType: '', modelId: '' })

// ---------------- 消息落地：?modelId= 白名单参数 ----------------
const route = useRoute()
/** 当前生效的消息关联车型 ID（非空时展示来源提示条） */
const fromModelId = ref('')

/** 提示条中的车型名：优先取列表行数据，取不到时用兜底文案 */
const modelLabel = computed(() => {
  if (!fromModelId.value) return ''
  const hit = tableData.value.find(row => String(row.modelId) === fromModelId.value)
  return hit ? `${hit.brandName || ''} ${hit.modelName || ''}`.trim() : '指定车型'
})

function applyRouteQuery() {
  const { modelId } = pickQuery(route.query, ['modelId'])
  fromModelId.value = modelId === undefined ? '' : String(modelId)
  query.modelId = modelId === undefined ? '' : modelId
}

/** 关闭来源提示条：清掉车型条件，回到全量预警 */
function clearModelFilter() {
  fromModelId.value = ''
  query.modelId = ''
  search()
}

/** 重置筛选：同时撤掉消息落地带来的车型条件，避免提示条与列表条件不一致 */
function resetAll() {
  fromModelId.value = ''
  reset()
}

async function handle(row) {
  try {
    await confirmRun(
      `确认将该预警（${row.brandName} ${row.modelName}，${row.alertTypeName}）标记为已处理？`,
      async () => {
        await handleStockAlert(row.id)
        notify.success('已标记处理')
        load()
      },
      { title: '处理预警' }
    )
  } catch {
    // 拦截器已提示（如 4016 已处理）
  }
}

onMounted(() => {
  applyRouteQuery()
  load()
})

// 同一页面内再次点击另一条预警消息（仅 query 变化）时按新车型重新筛选
watch(
  () => route.query.modelId,
  () => {
    applyRouteQuery()
    pagination.pageNum = 1
    load()
  }
)
</script>

<style scoped lang="scss">
/* 来源提示条：黑金体系下的浅金描边卡片，克制不抢表格视觉 */
.alert-source {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  padding: 10px 14px;
  margin-bottom: 14px;
  font-size: 13px;
  color: #4d545d;
  background: linear-gradient(180deg, #fdfcf9, #fff);
  border: 1px solid #e7e3d9;
  border-left: 3px solid #c9a96a;
  border-radius: 5px;

  &__text {
    line-height: 1.5;
  }

  &__clear {
    margin-left: auto;
  }
}
</style>

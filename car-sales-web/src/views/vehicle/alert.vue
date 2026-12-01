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
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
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
 */
import { onMounted } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { pageStockAlerts, handleStockAlert } from '@/api/vehicle'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmDanger, notify } from '@/utils/ui'
import { formatDate } from '@/utils'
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
} = usePagination(pageStockAlerts, { handleStatus: '', alertType: '' })

async function handle(row) {
  try {
    await confirmDanger(
      `确认将该预警（${row.brandName} ${row.modelName}，${row.alertTypeName}）标记为已处理？`,
      { title: '处理预警' }
    )
  } catch {
    return
  }
  try {
    await handleStockAlert(row.id)
    notify.success('已标记处理')
    load()
  } catch {
    // 拦截器已提示（如 4016 已处理）
  }
}

onMounted(() => {
  load()
})
</script>

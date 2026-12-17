<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <div class="search-field">
        <span class="search-field__label">满意度</span>
        <el-select
          v-model="query.satisfaction"
          placeholder="全部"
          clearable
          style="width: 130px"
          @change="doSearch"
        >
          <el-option
            v-for="item in satisfactionOptions"
            :key="item.value"
            :label="item.label"
            :value="Number(item.value)"
          />
        </el-select>
      </div>
      <div class="search-field">
        <span class="search-field__label">回访时间</span>
        <div class="date-range">
          <el-date-picker
            v-model="startDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="开始日期"
            style="width: 150px"
            @change="doSearch"
          />
          <span class="date-range__sep">至</span>
          <el-date-picker
            v-model="endDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="结束日期"
            style="width: 150px"
            @change="doSearch"
          />
        </div>
      </div>
      <el-button type="primary" :icon="Search" @click="doSearch">查询</el-button>
      <el-button :icon="Refresh" @click="doReset">重置</el-button>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="orderNo" label="订单号" width="160" show-overflow-tooltip />
        <el-table-column prop="customerName" label="客户" width="90" />
        <el-table-column label="回访方式" width="90" align="center">
          <template #default="{ row }">{{ row.visitWayName || '-' }}</template>
        </el-table-column>
        <el-table-column label="回访类型" width="100" align="center">
          <template #default="{ row }">{{ row.visitTypeName || '-' }}</template>
        </el-table-column>
        <el-table-column label="满意度" width="90" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="row.satisfactionName"
              size="small"
              :type="row.satisfaction === 4 ? 'danger' : 'success'"
            >
              {{ row.satisfactionName }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="需跟进" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.needFollow === 1" size="small" type="warning">是</el-tag>
            <span v-else class="text-muted">否</span>
          </template>
        </el-table-column>
        <el-table-column prop="content" label="回访内容" min-width="200" show-overflow-tooltip />
        <el-table-column prop="visitByName" label="回访人" width="90" />
        <el-table-column label="回访时间" width="150">
          <template #default="{ row }">{{ formatDate(row.visitTime, true) }}</template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合条件的回访记录' : '暂无回访记录'"
            :description="hasFilter ? '试试调整满意度或回访时间' : '登记回访后会显示在这里'"
            error-desc="回访记录加载失败，请检查网络后重试"
            @retry="doSearch"
          >
            <el-button v-if="hasFilter" @click="doReset">清空筛选</el-button>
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
 * 售后回访 - 回访记录页（需求 5.7，FR-7.4）。
 * 只读列表：按满意度、回访时间筛选。登记回访从「回访任务」页发起。
 */
import { computed, onMounted, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { pageRevisitRecords } from '@/api/revisit'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { formatDate } from '@/utils'
import { DICT_CODE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const { options: satisfactionOptions } = useDict(DICT_CODE.SATISFACTION)

const startDate = ref('')
const endDate = ref('')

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
} = usePagination(pageRevisitRecords, {
  satisfaction: '',
  visitTimeStart: '',
  visitTimeEnd: ''
})

const hasFilter = computed(
  () => query.satisfaction !== '' || Boolean(query.visitTimeStart || query.visitTimeEnd)
)

function syncDateRange() {
  query.visitTimeStart = startDate.value || ''
  query.visitTimeEnd = endDate.value || ''
}

function doSearch() {
  syncDateRange()
  search()
}

function doReset() {
  startDate.value = ''
  endDate.value = ''
  syncDateRange()
  reset()
}

onMounted(() => {
  load()
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.search-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.search-field {
  display: flex;
  align-items: center;
  gap: 8px;

  &__label {
    flex-shrink: 0;
    font-size: 14px;
    color: $ink-2;
  }
}

.date-range {
  display: flex;
  align-items: center;
  gap: 8px;
}

.date-range__sep {
  color: $muted;
  font-size: 13px;
}
</style>

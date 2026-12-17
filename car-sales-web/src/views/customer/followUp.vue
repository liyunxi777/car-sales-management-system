<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="客户">
          <el-input
            v-model="query.keyword"
            placeholder="姓名 / 电话"
            clearable
            style="width: 180px"
            @keyup.enter="doSearch"
            @clear="doSearch"
            @change="doSearch"
          />
        </el-form-item>
        <el-form-item label="跟进方式">
          <el-select
            v-model="query.followWay"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="doSearch"
          >
            <el-option
              v-for="item in followWayOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="userStore.isAdmin" label="跟进人">
          <el-select
            v-model="query.salesId"
            placeholder="全部"
            clearable
            filterable
            style="width: 150px"
            @change="doSearch"
          >
            <el-option
              v-for="item in salesOptions"
              :key="item.id"
              :label="item.name"
              :value="Number(item.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="跟进时间">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
            @change="doSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="doSearch">查询</el-button>
          <el-button :icon="Refresh" @click="doReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="customerName" label="客户姓名" width="100" show-overflow-tooltip>
          <template #default="{ row }">{{ row.customerName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="customerPhone" label="联系电话" width="130" />
        <el-table-column prop="salesName" label="跟进人" width="90" />
        <el-table-column label="跟进方式" width="90" align="center">
          <template #default="{ row }">{{ row.followWayName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="content" label="跟进内容" min-width="220" show-overflow-tooltip />
        <el-table-column label="跟进时间" width="150">
          <template #default="{ row }">{{ formatDate(row.followTime, true) }}</template>
        </el-table-column>
        <el-table-column label="下次跟进" width="150">
          <template #default="{ row }">{{ formatDate(row.nextFollowTime, true) }}</template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合筛选条件的跟进记录' : '暂无跟进记录'"
            :description="
              hasFilter ? '试试调整客户、跟进方式或时间范围' : '在客户详情中登记跟进后会显示在这里'
            "
            error-desc="跟进记录加载失败，请检查网络后重试"
            @retry="doSearch"
          >
            <el-button v-if="hasFilter" @click="doReset">清空筛选</el-button>
            <el-button v-else @click="router.push('/customer/list')">前往客户档案</el-button>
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
 * 客户管理 - 跟进记录总览页（需求 3.2 矩阵 / FR-3.5）。
 * 只读列表：跨客户展示全部跟进记录；新增跟进从「客户档案」详情发起。
 * 权限：ADMIN/FINANCE 查全部，SALES 查本人（服务端强制）；STOCK 无入口。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import { pageFollowUps } from '@/api/customer'
import { pageEmployees } from '@/api/employee'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { useUserStore } from '@/store/user'
import { formatDate } from '@/utils'
import { DICT_CODE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const router = useRouter()
const userStore = useUserStore()

const { options: followWayOptions } = useDict(DICT_CODE.FOLLOW_WAY)

const dateRange = ref([])
const salesOptions = ref([])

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
} = usePagination(pageFollowUps, {
  keyword: '',
  followWay: '',
  salesId: '',
  followTimeStart: '',
  followTimeEnd: ''
})

const hasFilter = computed(
  () =>
    Boolean(query.keyword || query.followWay || query.salesId) ||
    Boolean(query.followTimeStart || query.followTimeEnd)
)

/** 跟进人下拉（仅管理员可调员工接口） */
async function loadSalesOptions() {
  if (!userStore.isAdmin) return
  const res = await pageEmployees({ pageNum: 1, pageSize: 200 })
  salesOptions.value = res?.data?.records || []
}

function syncDateRange() {
  query.followTimeStart = dateRange.value?.[0] || ''
  query.followTimeEnd = dateRange.value?.[1] || ''
}

function doSearch() {
  syncDateRange()
  search()
}

function doReset() {
  dateRange.value = []
  syncDateRange()
  reset()
}

onMounted(() => {
  load()
  loadSalesOptions()
})
</script>

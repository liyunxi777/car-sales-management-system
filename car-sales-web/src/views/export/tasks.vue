<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="报表类型">
          <el-select
            v-model="query.reportType"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="search"
          >
            <el-option
              v-for="item in reportTypeOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 120px"
            @change="search"
          >
            <el-option
              v-for="item in statusOptions"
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

    <!-- 操作按钮区 -->
    <div class="table-toolbar">
      <el-button type="primary" :icon="Download" @click="openCreate">新建导出</el-button>
      <el-button :icon="RefreshRight" @click="load">刷新状态</el-button>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column label="报表类型" width="130">
          <template #default="{ row }">{{ row.reportTypeName || row.reportType }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="fileName" label="文件名" min-width="200" show-overflow-tooltip />
        <el-table-column label="大小" width="90" align="right">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column prop="finishTime" label="完成时间" width="160">
          <template #default="{ row }">{{ row.finishTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 2"
              link
              type="primary"
              :icon="Download"
              @click="download(row)"
            >
              下载
            </el-button>
            <el-tooltip v-if="row.status === 3 && row.failReason" :content="row.failReason">
              <el-button link type="danger">失败原因</el-button>
            </el-tooltip>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合条件的导出任务' : '暂无导出任务'"
            :description="hasFilter ? '试试调整报表类型或状态' : '创建导出后可在本页下载文件'"
            error-desc="导出记录加载失败，请检查网络后重试"
            @retry="load"
          >
            <el-button v-if="hasFilter" @click="reset">清空筛选</el-button>
            <el-button v-else type="primary" @click="openCreate">新建导出</el-button>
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

    <!-- 新建导出弹窗 -->
    <el-dialog v-model="createVisible" title="新建导出" width="460px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="报表类型" prop="reportType">
          <el-select v-model="form.reportType" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="item in reportTypeOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交导出</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 导出记录页（需求 5.10，FR-10.9 / FR-10.10）。
 * 权限：ADMIN/FINANCE/STOCK（路由 meta 控制，报表级权限后端校验）。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { Download, Refresh, RefreshRight, Search } from '@element-plus/icons-vue'
import { pageExportTasks, createExportTask, downloadExportFile } from '@/api/exportTask'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { downloadBlob, resolveFilename, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { DICT_CODE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const { options: reportTypeOptions } = useDict(DICT_CODE.REPORT_TYPE)
const { options: statusOptions } = useDict(DICT_CODE.EXPORT_STATUS)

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
} = usePagination(pageExportTasks, { reportType: '', status: '' })

const hasFilter = computed(() => Boolean(query.reportType) || query.status !== '')

function statusTagType(status) {
  return { 1: 'warning', 2: 'success', 3: 'danger' }[status] || 'info'
}

function formatSize(bytes) {
  if (bytes == null) return '-'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

// 新建导出
const createVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const dateRange = ref([])
const form = reactive({ reportType: '' })
const formRules = {
  reportType: [rules.required('请选择报表类型', 'change')]
}

function openCreate() {
  form.reportType = ''
  dateRange.value = []
  createVisible.value = true
}

async function submit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await createExportTask({
      reportType: form.reportType,
      params: {
        startDate: dateRange.value?.[0] || '',
        endDate: dateRange.value?.[1] || ''
      }
    })
    notify.success('导出任务已提交，稍后可在列表中下载')
    createVisible.value = false
    load()
  } catch {
    // 拦截器已提示（如并发超限）
  } finally {
    submitting.value = false
  }
}

async function download(row) {
  try {
    const res = await downloadExportFile(row.id)
    downloadBlob(res.data, resolveFilename(res, row.fileName || '导出.xlsx'))
  } catch {
    // 拦截器已提示
  }
}

onMounted(() => {
  load()
})
</script>

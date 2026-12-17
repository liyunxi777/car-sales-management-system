<template>
  <div class="page-container">
    <!-- 消息跳转落地：/revisit/task/:id 复用「来自消息」提示条（界面规格 §7.5） -->
    <FromMsgBar />

    <!-- 搜索区 -->
    <div class="search-bar">
      <div class="search-field">
        <span class="search-field__label">任务状态</span>
        <el-select
          v-model="query.status"
          placeholder="全部"
          clearable
          style="width: 150px"
          @change="doSearch"
        >
          <el-option
            v-for="item in statusOptions"
            :key="item.value"
            :label="item.label"
            :value="Number(item.value)"
          />
        </el-select>
      </div>
      <div class="search-field">
        <span class="search-field__label">计划回访日期</span>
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
        <el-table-column label="车辆" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.modelName || '-' }}
            <span class="text-muted">{{ row.vinCode || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="salesName" label="销售顾问" width="90" />
        <el-table-column label="计划回访" width="110">
          <template #default="{ row }">{{ row.planVisitDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="回访次数" width="90" align="center">
          <template #default="{ row }">{{ row.visitCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{
              row.statusName || row.status
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status !== 3"
              v-permission="[ROLE.ADMIN, ROLE.SALES]"
              link
              type="primary"
              @click="openDetail(row, true)"
            >
              登记回访
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合条件的回访任务' : '暂无回访任务'"
            :description="
              hasFilter ? '试试调整任务状态或计划回访日期' : '交车登记后会自动生成待回访任务'
            "
            error-desc="回访任务加载失败，请检查网络后重试"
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

    <!-- 详情抽屉（任务信息 + 回访记录 + 登记回访 + 关闭） -->
    <el-drawer v-model="drawerVisible" :title="`回访任务 - ${detail?.orderNo || ''}`" size="520px">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="客户">{{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="销售顾问">{{
            detail.salesName || '-'
          }}</el-descriptions-item>
          <el-descriptions-item label="车型">{{ detail.modelName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="VIN">{{ detail.vinCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="计划回访">{{
            detail.planVisitDate || '-'
          }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detail.status)" size="small">{{
              detail.statusName
            }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <!-- 登记回访 -->
        <div
          v-if="detail.status !== 3"
          v-permission="[ROLE.ADMIN, ROLE.SALES]"
          class="revisit-form"
        >
          <div class="section-title">登记回访</div>
          <el-form
            v-if="formVisible"
            ref="formRef"
            :model="form"
            :rules="formRules"
            label-width="80px"
          >
            <el-form-item label="回访方式" prop="visitWay">
              <el-select v-model="form.visitWay" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="item in followWayOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="Number(item.value)"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="回访类型" prop="visitType">
              <el-select v-model="form.visitType" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="item in visitTypeOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="Number(item.value)"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="满意度" prop="satisfaction">
              <el-select
                v-model="form.satisfaction"
                placeholder="请选择"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="item in satisfactionOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="Number(item.value)"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="回访内容" prop="content">
              <el-input
                v-model="form.content"
                type="textarea"
                :rows="3"
                maxlength="1000"
                placeholder="回访内容"
              />
            </el-form-item>
            <el-form-item label="需跟进">
              <el-switch v-model="form.needFollow" :active-value="1" :inactive-value="0" />
              <span class="text-muted switch-hint">「不满意」建议开启，可追加回访直至关闭</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" size="small" :loading="submitting" @click="submitRecord">
                提交回访
              </el-button>
              <el-button size="small" @click="formVisible = false">取消</el-button>
            </el-form-item>
          </el-form>
          <el-button v-else type="primary" size="small" :icon="Plus" @click="openRecordForm">
            登记回访
          </el-button>

          <!-- 关闭任务 -->
          <el-button
            v-if="detail.status === 2"
            type="success"
            size="small"
            :icon="CircleCheck"
            @click="doCloseTask"
          >
            关闭任务
          </el-button>
        </div>

        <!-- 回访记录时间线 -->
        <div class="section-title">回访记录</div>
        <el-timeline v-if="detail.records && detail.records.length" class="record-timeline">
          <el-timeline-item
            v-for="r in detail.records"
            :key="r.id"
            :timestamp="formatDate(r.visitTime, true)"
            placement="top"
          >
            <div class="record-item">
              <el-tag size="small" type="info">{{ r.visitTypeName || r.visitType }}</el-tag>
              <el-tag size="small" type="primary">{{ r.visitWayName || r.visitWay }}</el-tag>
              <el-tag
                v-if="r.satisfactionName"
                size="small"
                :type="r.satisfaction === 4 ? 'danger' : 'success'"
              >
                {{ r.satisfactionName }}
              </el-tag>
              <el-tag v-if="r.needFollow === 1" size="small" type="warning">需跟进</el-tag>
            </div>
            <div class="record-item__content">{{ r.content }}</div>
            <div class="record-item__meta text-muted">{{ r.visitByName || '' }}</div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无回访记录" :image-size="60" />
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
/**
 * 售后回访 - 回访任务页（需求 5.7，FR-7.3 / FR-7.4 / FR-7.5）。
 * 权限：查询 ADMIN/SALES/FINANCE（SALES 本人）；登记回访/关闭 ADMIN/SALES。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { CircleCheck, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { pageRevisitTasks, getRevisitTask, addRevisitRecord, closeRevisitTask } from '@/api/revisit'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone, formatDate } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'
import FromMsgBar from '@/components/FromMsgBar.vue'

const { options: statusOptions } = useDict(DICT_CODE.VISIT_TASK_STATUS)
const { options: visitTypeOptions } = useDict(DICT_CODE.VISIT_TYPE)
const { options: satisfactionOptions } = useDict(DICT_CODE.SATISFACTION)
const { options: followWayOptions } = useDict(DICT_CODE.FOLLOW_WAY)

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
} = usePagination(pageRevisitTasks, { status: '', planDateStart: '', planDateEnd: '' })

const hasFilter = computed(
  () => query.status !== '' || Boolean(query.planDateStart || query.planDateEnd)
)

// 覆盖 search/reset：把两个独立日期框的值同步到 query
function syncDateRange() {
  query.planDateStart = startDate.value || ''
  query.planDateEnd = endDate.value || ''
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

// 详情抽屉
const drawerVisible = ref(false)
const detail = ref(null)
const formVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)

const emptyForm = { visitWay: '', visitType: '', satisfaction: '', content: '', needFollow: 0 }
const form = reactive(deepClone(emptyForm))

const formRules = {
  visitWay: [rules.required('请选择回访方式', 'change')],
  visitType: [rules.required('请选择回访类型', 'change')],
  content: [rules.required('请输入回访内容')]
}

function statusTagType(status) {
  return { 1: 'warning', 2: 'primary', 3: 'success' }[status] || 'info'
}

async function openDetail(row, openForm = false) {
  drawerVisible.value = true
  formVisible.value = false
  await loadDetail(row.id)
  if (openForm) {
    openRecordForm()
  }
}

async function loadDetail(id) {
  const res = await getRevisitTask(id)
  detail.value = res?.data || null
}

function openRecordForm() {
  Object.assign(form, deepClone(emptyForm))
  formVisible.value = true
}

async function submitRecord() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await addRevisitRecord({
      orderId: detail.value.orderId,
      taskId: detail.value.id,
      ...form
    })
    notify.success('回访已登记')
    formVisible.value = false
    await loadDetail(detail.value.id)
    load()
  } catch {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

async function doCloseTask() {
  try {
    await confirmRun(
      '确认关闭该回访任务？关闭后不可再登记回访。',
      async () => {
        await closeRevisitTask(detail.value.id)
        notify.success('任务已关闭')
        drawerVisible.value = false
        load()
      },
      { title: '关闭任务' }
    )
  } catch {
    // 拦截器已提示
  }
}

// 消息跳转 /revisit/task/:id → 自动打开详情
const route = useRoute()
onMounted(() => {
  doSearch()
  if (route.params.id) {
    openDetail({ id: route.params.id })
  }
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.section-title {
  margin: 20px 0 12px;
  font-size: 14px;
  font-weight: 600;
  color: $ink;
}

.revisit-form {
  margin-top: 16px;
}

.switch-hint {
  margin-left: 8px;
  font-size: 12px;
}

.record-timeline {
  padding-left: 4px;
}

.record-item {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;

  &__content {
    margin-top: 6px;
    font-size: 13px;
    line-height: 1.6;
    color: $ink;
    white-space: pre-wrap;
  }

  &__meta {
    margin-top: 4px;
    font-size: 12px;
  }
}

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

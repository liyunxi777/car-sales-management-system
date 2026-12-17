<template>
  <div class="page-container">
    <!-- 消息跳转落地：/contract/:id 复用「来自消息」提示条（界面规格 §7.5） -->
    <FromMsgBar />

    <!-- 搜索区 -->
    <div class="search-bar">
      <el-input
        v-model="query.keyword"
        placeholder="合同编号 / 订单号 / 客户"
        clearable
        class="search-input"
        @keyup.enter="doSearch"
        @clear="doSearch"
        @change="doSearch"
      />
      <el-select
        v-model="query.status"
        placeholder="合同状态"
        clearable
        class="search-select"
        @change="doSearch"
      >
        <el-option
          v-for="opt in statusOptions"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <div class="date-range">
        <el-date-picker
          v-model="startDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="签约开始"
          style="width: 150px"
          @change="doSearch"
        />
        <span class="date-range__sep">至</span>
        <el-date-picker
          v-model="endDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="签约结束"
          style="width: 150px"
          @change="doSearch"
        />
      </div>
      <el-button type="primary" @click="doSearch">查询</el-button>
      <el-button @click="doReset">重置</el-button>
    </div>

    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button v-if="isSales || isAdmin" type="primary" @click="openCreate">登记合同</el-button>
    </div>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="tableData" border stripe>
      <el-table-column prop="contractNo" label="合同编号" width="160" />
      <el-table-column prop="orderNo" label="订单号" width="160" />
      <el-table-column prop="customerName" label="客户" width="100" />
      <el-table-column label="车辆" min-width="160">
        <template #default="{ row }">
          <div>{{ row.vinCode }}</div>
          <div class="text-muted">{{ row.modelName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="成交价" width="110" align="right">
        <template #default="{ row }">¥{{ formatMoney(row.dealPrice) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ row.statusName }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="签约日期" width="110">
        <template #default="{ row }">{{ formatDate(row.signDate) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-if="canEdit(row)" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="canDelete(row)" link type="danger" @click="doDelete(row)"
            >删除</el-button
          >
        </template>
      </el-table-column>
      <template #empty>
        <ListState
          :error="error"
          :loaded="loaded"
          :title="hasFilter ? '没有找到符合条件的合同' : '暂无购车合同'"
          :description="hasFilter ? '试试调整关键字或筛选条件' : '登记合同后会显示在这里'"
          error-desc="合同列表加载失败，请检查网络后重试"
          @retry="doSearch"
        >
          <el-button v-if="hasFilter" @click="doReset">清空筛选</el-button>
          <el-button v-else-if="isSales || isAdmin" type="primary" @click="openCreate">
            登记合同
          </el-button>
        </ListState>
      </template>
    </el-table>

    <!-- 分页 -->
    <el-pagination
      v-model:current-page="pagination.pageNum"
      v-model:page-size="pagination.pageSize"
      :total="pagination.total"
      :page-sizes="pagination.pageSizes"
      layout="total, sizes, prev, pager, next, jumper"
      @current-change="handlePageChange"
      @size-change="handleSizeChange"
    />

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="合同详情" size="520px">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="合同编号" :span="2">{{
            detail.contractNo
          }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detail.status)">{{ detail.statusName }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="客户">{{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="车辆">{{ detail.vinCode }}</el-descriptions-item>
          <el-descriptions-item label="车型" :span="2">{{ detail.modelName }}</el-descriptions-item>
          <el-descriptions-item label="成交价"
            >¥{{ formatMoney(detail.dealPrice) }}</el-descriptions-item
          >
          <el-descriptions-item label="定金"
            >¥{{ formatMoney(detail.depositAmount) }}</el-descriptions-item
          >
          <el-descriptions-item label="签约日期">{{
            formatDate(detail.signDate)
          }}</el-descriptions-item>
          <el-descriptions-item label="交付日期">{{
            formatDate(detail.deliveryDate)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="备注" :span="2">{{
            detail.remark
          }}</el-descriptions-item>
        </el-descriptions>
      </template>
    </el-drawer>

    <!-- 新建/编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="editingId ? '编辑合同' : '登记合同'" width="560px">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="订单" prop="orderId">
          <el-select
            v-model="form.orderId"
            placeholder="选择订单（已审核/已完成）"
            filterable
            style="width: 100%"
            :disabled="!!editingId"
          >
            <el-option
              v-for="o in orders"
              :key="o.id"
              :label="`${o.orderNo}（${o.customerName}）`"
              :value="o.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="合同编号">
          <el-input v-model="form.contractNo" placeholder="留空自动生成" />
        </el-form-item>
        <el-form-item label="成交价">
          <el-input v-model="form.dealPrice" placeholder="默认取订单成交价" />
        </el-form-item>
        <el-form-item label="定金">
          <el-input v-model="form.depositAmount" placeholder="元（选填）" />
        </el-form-item>
        <el-form-item label="签约日期" prop="signDate">
          <el-date-picker
            v-model="form.signDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="交付日期">
          <el-date-picker
            v-model="form.deliveryDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option
              v-for="opt in statusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import FromMsgBar from '@/components/FromMsgBar.vue'
import { useUserStore } from '@/store/user'
import { confirmRun, notify } from '@/utils/ui'
import { formatMoney, formatDate } from '@/utils'
import { DICT_CODE } from '@/utils/constants'
import {
  pageContracts,
  getContract,
  createContract,
  updateContract,
  deleteContract
} from '@/api/contract'
import { pageOrders } from '@/api/order'
import ListState from '@/components/ListState.vue'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)
const isSales = computed(() => userStore.isSales)

const { options: statusOptions } = useDict(DICT_CODE.CONTRACT_STATUS)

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
  reset,
  handlePageChange,
  handleSizeChange
} = usePagination(pageContracts, { keyword: '', status: '' })

const hasFilter = computed(
  () => Boolean(query.keyword || query.status) || Boolean(startDate.value || endDate.value)
)

function doSearch() {
  pagination.pageNum = 1
  const extra = {}
  if (startDate.value) extra.signDateStart = startDate.value
  if (endDate.value) extra.signDateEnd = endDate.value
  return load(extra)
}

function doReset() {
  startDate.value = ''
  endDate.value = ''
  reset()
}

function statusTagType(status) {
  return { 1: 'warning', 2: 'success', 3: 'info' }[status] || 'info'
}

// 未交车可编辑（SALES 列表已是本人）；已交车仅 ADMIN
function canEdit(row) {
  if (row.orderDelivered === 1) return isAdmin.value
  return isAdmin.value || isSales.value
}
function canDelete(row) {
  return isAdmin.value && row.orderDelivered !== 1
}

// ---------------- 详情 ----------------
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(row) {
  detailVisible.value = true
  const res = await getContract(row.id)
  detail.value = res.data
}

// ---------------- 新建/编辑/删除 ----------------
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const orders = ref([])
const form = reactive({
  orderId: null,
  contractNo: '',
  dealPrice: '',
  depositAmount: '',
  signDate: '',
  deliveryDate: '',
  status: null,
  remark: ''
})
const formRules = {
  orderId: [{ required: true, message: '请选择订单', trigger: 'change' }],
  signDate: [{ required: true, message: '请选择签约日期', trigger: 'change' }]
}

async function loadOrders() {
  const [a, b] = await Promise.all([
    pageOrders({ status: 3, pageNum: 1, pageSize: 200 }),
    pageOrders({ status: 4, pageNum: 1, pageSize: 200 })
  ])
  orders.value = [...(a.data.records || []), ...(b.data.records || [])]
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    orderId: null,
    contractNo: '',
    dealPrice: '',
    depositAmount: '',
    signDate: '',
    deliveryDate: '',
    status: null,
    remark: ''
  })
  formVisible.value = true
  loadOrders()
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    orderId: row.orderId,
    contractNo: row.contractNo,
    dealPrice: row.dealPrice ?? '',
    depositAmount: row.depositAmount ?? '',
    signDate: row.signDate || '',
    deliveryDate: row.deliveryDate || '',
    status: row.status,
    remark: row.remark || ''
  })
  formVisible.value = true
  loadOrders()
}

async function saveForm() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = {
      orderId: form.orderId,
      contractNo: form.contractNo,
      dealPrice: form.dealPrice,
      depositAmount: form.depositAmount,
      signDate: form.signDate,
      deliveryDate: form.deliveryDate,
      status: form.status,
      remark: form.remark
    }
    if (editingId.value) {
      await updateContract(editingId.value, payload)
    } else {
      await createContract(payload)
    }
    notify.success(editingId.value ? '合同已更新' : '合同登记成功')
    formVisible.value = false
    await doSearch()
  } finally {
    saving.value = false
  }
}

async function doDelete(row) {
  await confirmRun(
    `确认删除合同 ${row.contractNo}？`,
    async () => {
      await deleteContract(row.id)
      notify.success('删除成功')
      await doSearch()
    },
    { confirmText: '删除' }
  )
}

// 消息跳转 /contract/:id → 自动打开详情；列表页进入时加载列表数据
const route = useRoute()
onMounted(() => {
  load()
  if (route.params.id) {
    openDetail({ id: route.params.id })
  }
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

/* 搜索区：横向排列 + 控件固定宽度（避免 el-input/el-select 默认 width:100% 撑满整行） */
.search-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.search-input {
  width: 240px;
}

.search-select {
  width: 150px;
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

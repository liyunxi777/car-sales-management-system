<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-input
        v-model="query.keyword"
        placeholder="订单号 / 客户姓名 / 电话"
        clearable
        class="search-input"
        @keyup.enter="doSearch"
        @clear="doSearch"
        @change="doSearch"
      />
      <el-select
        v-model="query.status"
        placeholder="订单状态"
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
      <el-button type="primary" @click="doSearch">查询</el-button>
      <el-button @click="doReset">重置</el-button>
    </div>

    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button v-if="isSales" type="primary" @click="openCreate">新建订单</el-button>
    </div>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="tableData" border stripe>
      <el-table-column prop="orderNo" label="订单号" width="160" />
      <el-table-column prop="customerName" label="客户" width="100" />
      <el-table-column label="车辆" min-width="180">
        <template #default="{ row }">
          <div>{{ row.vinCode }}</div>
          <div class="text-muted">{{ row.modelName }} · {{ row.color }}</div>
        </template>
      </el-table-column>
      <el-table-column label="成交价" width="110" align="right">
        <template #default="{ row }">¥{{ formatMoney(row.dealPrice) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ row.statusName }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatDate(row.createTime, true) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-if="canPayment(row)" link type="success" @click="doPayment(row)"
            >确认收款</el-button
          >
          <el-button v-if="canEdit(row)" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="canSubmit(row)" link type="success" @click="doSubmit(row)"
            >提交</el-button
          >
          <el-button v-if="canDelete(row)" link type="danger" @click="doDelete(row)"
            >删除</el-button
          >
        </template>
      </el-table-column>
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
    <el-drawer v-model="detailVisible" title="订单详情" size="560px">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号" :span="2">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detail.status)">{{ detail.statusName }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="销售顾问">{{ detail.salesName }}</el-descriptions-item>
          <el-descriptions-item label="客户"
            >{{ detail.customerName }}（{{ detail.customerPhone }}）</el-descriptions-item
          >
          <el-descriptions-item label="车辆">{{ detail.vinCode }}</el-descriptions-item>
          <el-descriptions-item label="车型" :span="2"
            >{{ detail.brandName }} {{ detail.modelName }} ·
            {{ detail.color }}</el-descriptions-item
          >
          <el-descriptions-item label="成交价"
            >¥{{ formatMoney(detail.dealPrice) }}</el-descriptions-item
          >
          <el-descriptions-item label="定金"
            >¥{{ formatMoney(detail.depositAmount) }}</el-descriptions-item
          >
          <el-descriptions-item label="优惠"
            >¥{{ formatMoney(detail.discountAmount) }}</el-descriptions-item
          >
          <el-descriptions-item label="交车状态">
            <el-tag :type="detail.delivered === 1 ? 'success' : 'info'">
              {{ detail.delivered === 1 ? '已交车' : '未交车' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.delivered === 1" label="交车日期">{{
            formatDate(detail.deliveryDate)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.submitTime" label="提交时间">{{
            formatDate(detail.submitTime, true)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.auditRemark" label="审核意见" :span="2">{{
            detail.auditRemark
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.cancelReason" label="取消原因" :span="2">{{
            detail.cancelReason
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="备注" :span="2">{{
            detail.remark
          }}</el-descriptions-item>
        </el-descriptions>

        <!-- 状态操作 -->
        <div v-if="detailActions.length" class="detail-actions">
          <el-button
            v-for="act in detailActions"
            :key="act.key"
            :type="act.type"
            @click="act.handler"
          >
            {{ act.label }}
          </el-button>
        </div>

        <!-- 流转日志 -->
        <el-divider content-position="left">流转日志</el-divider>
        <el-timeline>
          <el-timeline-item
            v-for="log in logs"
            :key="log.id"
            :timestamp="formatDate(log.createTime, true)"
          >
            <div>
              <strong>{{ log.actionName }}</strong>
              <span class="text-muted">（{{ log.operatorName }}）</span>
              <span v-if="log.beforeStatusName && log.afterStatusName" class="text-muted">
                {{ log.beforeStatusName }} → {{ log.afterStatusName }}
              </span>
            </div>
            <div v-if="log.remark" class="text-muted">{{ log.remark }}</div>
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>

    <!-- 新建/编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="editingId ? '编辑订单' : '新建订单'" width="560px">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="客户" prop="customerId">
          <el-select
            v-model="form.customerId"
            placeholder="选择客户"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="c in customers"
              :key="c.id"
              :label="`${c.name}（${c.phone}）`"
              :value="c.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="车辆" prop="vehicleId">
          <el-select
            v-model="form.vehicleId"
            placeholder="选择在库车辆"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="v in vehicles"
              :key="v.id"
              :label="`${v.vinCode}（${v.modelName}）`"
              :value="v.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="成交价" prop="dealPrice">
          <el-input v-model="form.dealPrice" placeholder="元" />
        </el-form-item>
        <el-form-item label="定金">
          <el-input v-model="form.depositAmount" placeholder="元（选填）" />
        </el-form-item>
        <el-form-item label="优惠">
          <el-input v-model="form.discountAmount" placeholder="元（选填）" />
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

    <!-- 审核弹窗 -->
    <el-dialog v-model="auditVisible" title="订单审核" width="420px">
      <el-radio-group v-model="auditForm.pass">
        <el-radio :label="true">通过</el-radio>
        <el-radio :label="false">驳回</el-radio>
      </el-radio-group>
      <el-input
        v-model="auditForm.reason"
        type="textarea"
        :rows="2"
        :placeholder="auditForm.pass ? '审核意见（选填）' : '驳回原因（必填）'"
        class="mt10"
      />
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" @click="doAudit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 交车弹窗 -->
    <el-dialog v-model="deliveryVisible" title="交车登记" width="360px">
      <el-form label-width="90px">
        <el-form-item label="交车日期">
          <el-date-picker
            v-model="deliveryDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deliveryVisible = false">取消</el-button>
        <el-button type="primary" @click="doDelivery">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { useUserStore } from '@/store/user'
import { confirmRun, notify } from '@/utils/ui'
import { formatMoney, formatDate, pickQuery } from '@/utils'
import { DICT_CODE } from '@/utils/constants'
import {
  pageOrders,
  getOrder,
  listOrderLogs,
  createOrder,
  updateOrder,
  deleteOrder,
  submitOrder,
  auditOrder,
  withdrawOrder,
  paymentConfirmOrder,
  cancelOrder,
  deliveryOrder
} from '@/api/order'
import { pageCustomers } from '@/api/customer'
import { pageVehicles } from '@/api/vehicle'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)
const isSales = computed(() => userStore.isSales)
const isFinance = computed(() => userStore.isFinance)
const userId = computed(() => userStore.userId)

const { options: statusOptions } = useDict(DICT_CODE.ORDER_STATUS)

// 订单状态编码
const ST = { DRAFT: 1, PENDING: 2, AUDITED: 3, COMPLETED: 4, REJECTED: 5, CANCELED: 6 }

const startDate = ref('')
const endDate = ref('')
const { tableData, loading, query, pagination, load, reset, handlePageChange, handleSizeChange } =
  usePagination(pageOrders, { keyword: '', status: '' })

function doSearch() {
  pagination.pageNum = 1
  const extra = {}
  if (startDate.value) extra.startTime = startDate.value
  if (endDate.value) extra.endTime = endDate.value
  return load(extra)
}

function doReset() {
  startDate.value = ''
  endDate.value = ''
  reset()
}

function statusTagType(status) {
  return (
    { 1: 'info', 2: 'warning', 3: 'primary', 4: 'success', 5: 'danger', 6: 'info' }[status] ||
    'info'
  )
}

function isOwner(row) {
  return String(row.salesId) === userId.value
}

function canEdit(row) {
  return (row.status === ST.DRAFT || row.status === ST.REJECTED) && isSales.value && isOwner(row)
}
function canSubmit(row) {
  return (row.status === ST.DRAFT || row.status === ST.REJECTED) && isSales.value && isOwner(row)
}
function canDelete(row) {
  return (row.status === ST.DRAFT || row.status === ST.REJECTED) && isSales.value && isOwner(row)
}
/** 财务对「已审核」订单可在列表直接确认收款（FR-5.6） */
function canPayment(row) {
  return row.status === ST.AUDITED && isFinance.value
}

// ---------------- 详情与状态操作 ----------------
const detailVisible = ref(false)
const detail = ref(null)
const logs = ref([])

async function openDetail(row) {
  detailVisible.value = true
  const [dres, lres] = await Promise.all([getOrder(row.id), listOrderLogs(row.id)])
  detail.value = dres.data
  logs.value = lres.data || []
}

const detailActions = computed(() => {
  if (!detail.value) return []
  const d = detail.value
  const acts = []
  if ((d.status === ST.DRAFT || d.status === ST.REJECTED) && isSales.value && isOwner(d)) {
    acts.push({ key: 'submit', label: '提交审核', type: 'primary', handler: () => doSubmit(d) })
  }
  if (d.status === ST.PENDING && isSales.value && isOwner(d)) {
    acts.push({ key: 'withdraw', label: '撤回', type: 'warning', handler: () => doWithdraw(d) })
  }
  if (d.status === ST.PENDING && isAdmin.value) {
    acts.push({ key: 'audit', label: '审核', type: 'primary', handler: () => openAudit(d) })
  }
  if (canPayment(d)) {
    acts.push({ key: 'payment', label: '收款确认', type: 'success', handler: () => doPayment(d) })
  }
  const cancelable =
    (d.status === ST.DRAFT || d.status === ST.PENDING || d.status === ST.REJECTED) &&
    (isAdmin.value || (isSales.value && isOwner(d)))
  if (cancelable || (d.status === ST.AUDITED && isAdmin.value)) {
    acts.push({ key: 'cancel', label: '取消订单', type: 'danger', handler: () => doCancel(d) })
  }
  if (
    d.status === ST.COMPLETED &&
    d.delivered !== 1 &&
    (isAdmin.value || (isSales.value && isOwner(d)))
  ) {
    acts.push({
      key: 'delivery',
      label: '交车登记',
      type: 'success',
      handler: () => openDelivery(d)
    })
  }
  return acts
})

async function refreshDetail() {
  const dres = await getOrder(detail.value.id)
  detail.value = dres.data
  const lres = await listOrderLogs(detail.value.id)
  logs.value = lres.data || []
}

async function doSubmit(row) {
  const done = await confirmRun(`确认提交订单 ${row.orderNo} 审核？提交后将占用车辆。`, () =>
    submitOrder(row.id)
  )
  if (!done) return
  notify.success('已提交审核')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

const auditVisible = ref(false)
const auditForm = reactive({ pass: true, reason: '' })
let auditTarget = null
function openAudit(row) {
  auditTarget = row
  auditForm.pass = true
  auditForm.reason = ''
  auditVisible.value = true
}
async function doAudit() {
  if (!auditForm.pass && !auditForm.reason) {
    notify.warning('驳回必须填写原因')
    return
  }
  await auditOrder(auditTarget.id, { pass: auditForm.pass, reason: auditForm.reason })
  notify.success('审核完成')
  auditVisible.value = false
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doWithdraw(row) {
  const done = await confirmRun('确认撤回该订单？撤回后车辆将释放为在库。', () =>
    withdrawOrder(row.id)
  )
  if (!done) return
  notify.success('已撤回')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doPayment(row) {
  const done = await confirmRun('确认收款？确认后订单完成、车辆置为已售。', () =>
    paymentConfirmOrder(row.id)
  )
  if (!done) return
  notify.success('收款确认完成')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doCancel(row) {
  // 取消原因在确认阶段取：只有「用户取消输入」才中断，接口失败照常上抛
  let reason
  try {
    const { value } = await ElMessageBox.prompt('请输入取消原因', '取消订单', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPlaceholder: '取消原因（选填）'
    })
    reason = value || ''
  } catch {
    return // 用户取消/关闭输入框
  }
  await cancelOrder(row.id, reason)
  notify.success('订单已取消')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

const deliveryVisible = ref(false)
const deliveryDate = ref('')
let deliveryTarget = null
function openDelivery(row) {
  deliveryTarget = row
  deliveryDate.value = ''
  deliveryVisible.value = true
}
async function doDelivery() {
  if (!deliveryDate.value) {
    notify.warning('请选择交车日期')
    return
  }
  await deliveryOrder(deliveryTarget.id, deliveryDate.value)
  notify.success('交车登记完成')
  deliveryVisible.value = false
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

// ---------------- 新建/编辑/删除 ----------------
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const customers = ref([])
const vehicles = ref([])
const form = reactive({
  customerId: null,
  vehicleId: null,
  dealPrice: '',
  depositAmount: '',
  discountAmount: '',
  remark: ''
})
const formRules = {
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }],
  vehicleId: [{ required: true, message: '请选择车辆', trigger: 'change' }],
  dealPrice: [{ required: true, message: '请输入成交价', trigger: 'blur' }]
}

async function loadOptions() {
  const [cres, vres] = await Promise.all([
    pageCustomers({ pageNum: 1, pageSize: 200 }),
    pageVehicles({ status: 1, pageNum: 1, pageSize: 200 })
  ])
  customers.value = cres.data.records || []
  vehicles.value = vres.data.records || []
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    customerId: null,
    vehicleId: null,
    dealPrice: '',
    depositAmount: '',
    discountAmount: '',
    remark: ''
  })
  formVisible.value = true
  // 返回下拉加载 Promise，便于深链预填时等选项就绪再选值
  return loadOptions()
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    customerId: row.customerId,
    vehicleId: row.vehicleId,
    dealPrice: row.dealPrice ?? '',
    depositAmount: row.depositAmount ?? '',
    discountAmount: row.discountAmount ?? '',
    remark: row.remark || ''
  })
  formVisible.value = true
  loadOptions()
}

async function saveForm() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editingId.value) {
      await updateOrder(editingId.value, form)
    } else {
      await createOrder(form)
    }
    notify.success(editingId.value ? '订单已更新' : '订单创建成功')
    formVisible.value = false
    await doSearch()
  } finally {
    saving.value = false
  }
}

async function doDelete(row) {
  await confirmRun(
    `确认删除订单 ${row.orderNo}？`,
    async () => {
      await deleteOrder(row.id)
      notify.success('删除成功')
      await doSearch()
    },
    { confirmText: '删除' }
  )
}

// 消息跳转 /order/:id → 自动打开详情；列表页进入时加载列表数据
const route = useRoute()

/**
 * 首页卡片 / 消息落地使用的 query 白名单，白名单外的参数一律忽略：
 * - `status`：订单状态默认筛选（如审核待办卡片 `?status=2` 待审核）；
 * - `customerId`：从客户详情「转订单」进入时预填新建订单的客户。
 */
const ROUTE_QUERY_WHITELIST = ['status', 'customerId']

/** 订单状态合法值（1 草稿 / 2 待审核 / 3 已审核 / 4 已完成 / 5 已驳回 / 6 已取消） */
const ORDER_STATUS = [1, 2, 3, 4, 5, 6]

/** 把白名单参数灌入查询条件（非法值按未传处理） */
function applyRouteQuery() {
  const params = pickQuery(route.query, ROUTE_QUERY_WHITELIST)
  if (params.status !== undefined) {
    const status = Number(params.status)
    // 字典项 value 为字符串（见 DictItemVO），此处与状态下拉的取值类型保持一致
    query.status = ORDER_STATUS.includes(status) ? String(status) : ''
  }
  return params
}

/** 转订单预填：打开新建订单并选中来源客户（仅销售顾问可下单，其他角色忽略） */
async function prefillCustomer(customerId) {
  await openCreate()
  const hit = customers.value.find(item => String(item.id) === String(customerId))
  if (hit) {
    form.customerId = hit.id
  } else {
    notify.warning('该客户不在当前可下单范围内')
  }
}

onMounted(async () => {
  const params = applyRouteQuery()
  await load()
  if (route.params.id) {
    openDetail({ id: route.params.id })
  }
  if (params.customerId && isSales.value) {
    await prefillCustomer(params.customerId)
  }
})

// 同一页面内再次通过卡片/消息进入（仅 query 变化，组件不重建）时重新筛选
watch(
  () => route.query,
  () => {
    applyRouteQuery()
    doSearch()
  }
)
</script>

<style scoped>
.detail-actions {
  margin: 16px 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.mt10 {
  margin-top: 10px;
}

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
  color: #909399;
  font-size: 13px;
}
</style>

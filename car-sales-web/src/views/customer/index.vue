<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="姓名 / 手机号"
            clearable
            style="width: 160px"
            @keyup.enter="search"
            @clear="search"
            @change="search"
          />
        </el-form-item>
        <el-form-item label="跟进状态">
          <el-select
            v-model="query.followDue"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="onFollowDueChange"
          >
            <el-option label="全部" value="" />
            <el-option label="今日待跟进" :value="FOLLOW_DUE.TODAY" />
            <el-option label="已逾期" :value="FOLLOW_DUE.OVERDUE" />
          </el-select>
        </el-form-item>
        <el-form-item label="意向等级">
          <el-select
            v-model="query.intentLevel"
            placeholder="全部"
            clearable
            style="width: 120px"
            @change="search"
          >
            <el-option
              v-for="item in levelOptions"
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
            :disabled="Boolean(query.followDue)"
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
        <el-form-item label="来源">
          <el-select
            v-model="query.source"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="search"
          >
            <el-option
              v-for="item in sourceOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="isAdmin" label="归属销售">
          <el-select
            v-model="query.salesId"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="search"
          >
            <el-option v-for="s in salesOptions" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 筛选范围提示：跟进状态与客户状态互斥，这里说明锁定关系并提供清除 -->
    <div v-if="query.followDue" class="scope-hint">
      <span>{{ scopeHintText }}</span>
      <span class="scope-hint__spacer"></span>
      <el-button link type="primary" @click="clearFollowDue">清除</el-button>
    </div>

    <!-- 操作按钮区 -->
    <div class="table-toolbar">
      <el-button
        v-permission="[ROLE.ADMIN, ROLE.SALES]"
        type="primary"
        :icon="Plus"
        @click="openCreate"
      >
        新增客户
      </el-button>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <!-- 刷新失败：保留上次数据并提示，不退回空态 -->
      <el-alert
        v-if="error && tableData.length"
        class="table-card__alert"
        type="warning"
        :closable="false"
        show-icon
        title="刷新失败，显示上次数据"
      />

      <!-- 首次加载失败：错误态与空态互斥 -->
      <div v-if="error && !loaded" class="state-block">
        <el-icon class="state-block__icon"><WarningFilled /></el-icon>
        <div class="state-block__title">加载失败</div>
        <div class="state-block__desc">客户列表加载失败，请检查网络后重试</div>
        <div class="state-block__actions">
          <el-button type="primary" :icon="Refresh" @click="load">重试</el-button>
        </div>
      </div>

      <template v-else>
        <el-table
          v-loading="loading"
          :data="tableData"
          border
          stripe
          :row-class-name="rowClassName"
        >
          <el-table-column label="姓名" width="90" show-overflow-tooltip>
            <template #default="{ row }">
              <span
                v-if="followState(row).kind === 'overdue'"
                class="overdue-dot"
                aria-hidden="true"
              ></span>
              {{ row.name }}
            </template>
          </el-table-column>
          <el-table-column label="性别" width="56" align="center">
            <template #default="{ row }">{{ row.genderName || '-' }}</template>
          </el-table-column>
          <el-table-column prop="phone" label="手机号" width="120" />
          <el-table-column label="意向车型" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.intentBrandName || '' }} {{ row.intentModelName || '' }}
              <span v-if="!row.intentModelName" class="text-muted">未指定</span>
            </template>
          </el-table-column>
          <el-table-column label="意向等级" width="84" align="center">
            <template #default="{ row }">
              <el-tag :type="levelTagType(row.intentLevel)" size="small">{{
                row.intentLevelName || row.intentLevel
              }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="90">
            <template #default="{ row }">{{ row.sourceName || '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="84" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)">{{ row.statusName || row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="归属销售" width="90">
            <template #default="{ row }">{{ row.salesName || '-' }}</template>
          </el-table-column>
          <el-table-column label="下次跟进" width="170">
            <template #default="{ row }">
              <template v-if="followState(row).kind === 'overdue'">
                <span class="text-danger">{{ formatDate(row.nextFollowTime, true) }}</span>
                <el-tag size="small" class="tag-overdue" style="margin-left: 6px">
                  逾期 {{ followState(row).days }} 天
                </el-tag>
              </template>
              <template v-else-if="followState(row).kind === 'today'">
                <span>{{ formatDate(row.nextFollowTime, true) }}</span>
                <el-tag size="small" class="tag-today" style="margin-left: 6px">今日</el-tag>
              </template>
              <span v-else class="text-muted">{{ formatDate(row.nextFollowTime, true) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openView(row)">详情</el-button>
              <el-button
                v-permission="[ROLE.ADMIN, ROLE.SALES]"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button v-permission="[ROLE.ADMIN]" link type="warning" @click="openAssign(row)">
                转移
              </el-button>
              <el-button
                v-permission="[ROLE.ADMIN, ROLE.SALES]"
                link
                type="danger"
                @click="remove(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>

          <template #empty>
            <div class="state-block">
              <el-empty :image-size="72">
                <template #description>
                  <div class="state-block__title">{{ emptyTitle }}</div>
                  <div class="state-block__desc">{{ emptyDesc }}</div>
                </template>
                <el-button
                  v-if="!hasFilter"
                  v-permission="[ROLE.ADMIN, ROLE.SALES]"
                  type="primary"
                  :icon="Plus"
                  @click="openCreate"
                >
                  新增客户
                </el-button>
                <el-button v-else :icon="Refresh" @click="resetFilters">清空筛选</el-button>
              </el-empty>
            </div>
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
      </template>
    </div>

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增客户' : '编辑客户'"
      width="560px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" placeholder="客户姓名" maxlength="32" />
        </el-form-item>
        <el-form-item label="性别" prop="gender">
          <el-radio-group v-model="form.gender">
            <el-radio v-for="item in genderOptions" :key="item.value" :value="Number(item.value)">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="11 位手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="意向品牌" prop="intentBrandId">
          <el-select
            v-model="form.intentBrandId"
            placeholder="选填"
            clearable
            style="width: 100%"
            @change="onFormBrandChange"
          >
            <el-option v-for="b in brandOptions" :key="b.id" :label="b.brandName" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="意向车型" prop="intentModelId">
          <el-select v-model="form.intentModelId" placeholder="选填" clearable style="width: 100%">
            <el-option
              v-for="m in formModelOptions"
              :key="m.id"
              :label="m.modelName"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="意向等级" prop="intentLevel">
          <el-select v-model="form.intentLevel" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="item in levelOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="客户来源" prop="source">
          <el-select v-model="form.source" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="item in sourceOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="isAdmin" label="归属销售" prop="salesId">
          <el-select v-model="form.salesId" placeholder="请选择" style="width: 100%">
            <el-option v-for="s in salesOptions" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="下次跟进" prop="nextFollowTime">
          <el-date-picker
            v-model="nextDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 150px"
          />
          <el-time-picker
            v-model="nextTime"
            value-format="HH:mm:ss"
            placeholder="时分秒"
            style="width: 130px; margin-left: 8px"
          />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            placeholder="选填"
            maxlength="500"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉（客户信息 + 跟进记录 + 为客户开单） -->
    <CustomerDetailDrawer
      v-model="drawerVisible"
      :customer-id="currentCustomerId"
      :customer-name="currentCustomerName"
      @changed="load"
    />

    <!-- 转移归属弹窗 -->
    <el-dialog
      v-model="assignVisible"
      title="转移客户归属"
      width="400px"
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-form-item label="当前归属">
          <span>{{ assignCustomerName }}</span>
        </el-form-item>
        <el-form-item label="新归属">
          <el-select v-model="assignSalesId" placeholder="请选择销售顾问" style="width: 100%">
            <el-option v-for="s in salesOptions" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="assignSubmitting" @click="submitAssign"
          >确认转移</el-button
        >
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 客户管理页（需求 5.3，FR-3.x）。
 * 权限：查询四角色；新增/编辑/删除 ADMIN、SALES（本人）；转移仅 ADMIN；跟进查询/新增同上（后端双重校验）。
 *
 * 跟进闭环（本轮）：
 * - 「跟进状态」筛选映射 followDue=TODAY|OVERDUE，由服务端计算时间边界（SALES 自动限定本人）；
 *   选中后客户状态锁定「跟进中」，并在搜索区下方说明范围，避免两个条件互相矛盾；
 * - 「下次跟进」按自然日标出逾期 / 今日，逾期行弱提示（不整行红字）；
 * - 首页工作台深链（?followDue=）与快捷入口（?action=create）在 onMounted 与 route.query 变更时生效
 *   （keep-alive 下同组件复用不会重新挂载）。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Refresh, Search, WarningFilled } from '@element-plus/icons-vue'
import {
  pageCustomers,
  createCustomer,
  updateCustomer,
  deleteCustomer,
  assignCustomer
} from '@/api/customer'
import { getBrandOptions, getModelOptions } from '@/api/brandModel'
import { pageEmployees } from '@/api/employee'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone, formatDate, pickQuery } from '@/utils'
import { useUserStore } from '@/store/user'
import { DICT_CODE, ROLE } from '@/utils/constants'
import CustomerDetailDrawer from './components/CustomerDetailDrawer.vue'

/** 跟进状态筛选值（与后端 CustomerQuery.followDue 一致） */
const FOLLOW_DUE = { TODAY: 'TODAY', OVERDUE: 'OVERDUE' }

const route = useRoute()
const router = useRouter()

const { options: genderOptions } = useDict(DICT_CODE.GENDER)
const { options: levelOptions } = useDict(DICT_CODE.INTENT_LEVEL)
const { options: sourceOptions } = useDict(DICT_CODE.CUSTOMER_SOURCE)
const { options: statusOptions } = useDict(DICT_CODE.CUSTOMER_STATUS)

const userStore = useUserStore()
const isAdmin = computed(() => userStore.role === ROLE.ADMIN)
const canCreate = computed(() => userStore.hasRole([ROLE.ADMIN, ROLE.SALES]))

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
  handleSizeChange,
  reloadAfterRemove
} = usePagination(pageCustomers, {
  keyword: '',
  followDue: '',
  intentLevel: '',
  status: '',
  source: '',
  salesId: '',
  // 深链白名单参数（modelId 后端筛选待并行开发，前端先透传，后端就绪后无需再改页面）
  modelId: ''
})

const brandOptions = ref([])
const salesOptions = ref([])

// 新增/编辑表单
const formVisible = ref(false)
const formMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)
const formModelOptions = ref([])

const emptyForm = {
  name: '',
  gender: 0,
  phone: '',
  intentBrandId: '',
  intentModelId: '',
  intentLevel: 'C',
  source: '',
  salesId: '',
  nextFollowTime: '',
  remark: ''
}
const form = reactive(deepClone(emptyForm))

const formRules = {
  name: [rules.required('请输入客户姓名')],
  phone: [
    rules.required('请输入手机号'),
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  source: [rules.required('请选择客户来源', 'change')],
  salesId: [rules.required('请选择归属销售', 'change')]
}

// 详情抽屉
const drawerVisible = ref(false)
const currentCustomerId = ref(null)
const currentCustomerName = ref('')

// 转移归属
const assignVisible = ref(false)
const assignSubmitting = ref(false)
const assignCustomerName = ref('')
const assignCustomerId = ref(null)
const assignSalesId = ref('')

/**
 * 下次跟进时间拆成「日期 + 时分秒」两个下拉控件（el-date-picker / el-time-picker），
 * 选择结果自动拼回 nextFollowTime（YYYY-MM-DD HH:mm:ss），提交逻辑不变。
 */
function useSplitDateTime(source, key) {
  const date = ref('')
  const time = ref('')
  watch([date, time], ([d, t]) => {
    source[key] = d ? `${d} ${t || '00:00:00'}` : ''
  })
  const sync = () => {
    const v = source[key] || ''
    date.value = v ? v.slice(0, 10) : ''
    time.value = v ? v.slice(11, 19) || '00:00:00' : ''
  }
  return { date, time, sync }
}

const {
  date: nextDate,
  time: nextTime,
  sync: syncNextSplit
} = useSplitDateTime(form, 'nextFollowTime')

const scopeHintText = computed(() =>
  query.followDue === FOLLOW_DUE.OVERDUE
    ? '正在查看已逾期客户，按逾期天数从多到少优先处理；客户状态已锁定为「跟进中」'
    : '正在查看今日待跟进的客户；客户状态已锁定为「跟进中」'
)

const hasFilter = computed(() =>
  Boolean(
    query.keyword ||
    query.followDue ||
    query.intentLevel ||
    query.status !== '' ||
    query.source !== '' ||
    query.salesId !== ''
  )
)

const emptyTitle = computed(() => (hasFilter.value ? '没有找到符合条件的客户' : '还没有客户'))
const emptyDesc = computed(() =>
  hasFilter.value ? '试试调整关键字或筛选条件' : '录入客户后即可开始跟进与开单'
)

function levelTagType(level) {
  return { H: 'danger', A: 'warning', B: 'primary', C: 'info' }[level] || 'info'
}

function statusTagType(status) {
  return { 1: 'primary', 2: 'success', 3: 'info' }[status] || 'info'
}

/**
 * 逾期 / 今日判定。
 * 仅「跟进中」且下次跟进时间非空时参与；已成交/已流失永不标逾期。
 * 按自然日比较（先经 formatDate 归一化，兼容后端数组形态的日期）。
 */
function followState(row) {
  if (row?.status !== 1) return { kind: 'none', days: 0 }
  const text = formatDate(row.nextFollowTime, true)
  if (text === '-') return { kind: 'none', days: 0 }
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const target = new Date(`${text.slice(0, 10)}T00:00:00`)
  const days = Math.round((today.getTime() - target.getTime()) / 86400000)
  if (days > 0) return { kind: 'overdue', days }
  if (days === 0) return { kind: 'today', days: 0 }
  return { kind: 'future', days: 0 }
}

function rowClassName({ row }) {
  return followState(row).kind === 'overdue' ? 'is-overdue' : ''
}

// ---------- 路由参数（白名单：status / followDue / modelId / customerId；另支持 ?action=create） ----------

/**
 * 首页卡片 / 消息落地使用的 query 白名单，白名单外的参数一律忽略：
 * `followDue`（跟进逾期筛选）、`modelId`（意向车型）为后端筛选参数；
 * `customerId` 用于直接打开某客户详情（与 /customer/:id 等价）。
 */
const ROUTE_QUERY_WHITELIST = ['status', 'followDue', 'modelId', 'customerId']

function normalizeFollowDue(value) {
  return value === FOLLOW_DUE.TODAY || value === FOLLOW_DUE.OVERDUE ? value : ''
}

function normalizeStatus(value) {
  const num = Number(value)
  return [1, 2, 3].includes(num) ? num : ''
}

/** 上次已应用的筛选签名，避免路由清理/重复导航触发多余请求 */
let appliedQueryKey = '__init__'

/**
 * 应用路由筛选条件并查询。
 * @returns {boolean} 是否触发了查询
 */
function applyRouteQuery() {
  const params = pickQuery(route.query, ROUTE_QUERY_WHITELIST)
  const followDue = normalizeFollowDue(params.followDue)
  // 跟进状态非空时与服务端一致：客户状态固定「跟进中」
  const status = followDue ? 1 : normalizeStatus(params.status)
  const modelId = params.modelId !== undefined ? String(params.modelId) : ''
  const key = `${followDue}|${status}|${modelId}`
  if (key === appliedQueryKey) return false
  appliedQueryKey = key
  query.followDue = followDue
  query.status = status
  query.modelId = modelId
  search()
  return true
}

/**
 * 消息落地：/customer/:id（路由参数）或 ?customerId=（白名单）进入时自动打开对应客户详情。
 * 越权由抽屉内提示 + 拦截器统一弹错，不跳空白页。
 */
function syncRouteTarget() {
  const id = route.params.id || pickQuery(route.query, ['customerId']).customerId
  if (!id) return
  currentCustomerId.value = id
  drawerVisible.value = true
}

/** 清除 URL 上的指定参数，保留其余业务参数 */
function cleanRouteQuery(...keys) {
  const next = { ...route.query }
  keys.forEach(key => delete next[key])
  router.replace({ path: route.path, query: next })
}

/** 快捷入口 ?action=create：打开新增弹窗并清掉 query，避免刷新重复弹窗 */
function handleActionQuery() {
  if (route.query.action !== 'create') return
  if (!canCreate.value) {
    cleanRouteQuery('action')
    return
  }
  openCreate()
  cleanRouteQuery('action')
}

function onFollowDueChange() {
  // 选中跟进状态时客户状态锁定「跟进中」；清空后一并恢复「全部」，避免筛选条件残留
  query.status = query.followDue ? 1 : ''
  appliedQueryKey = `${query.followDue}|${query.status}`
  const next = { ...route.query }
  if (query.followDue) next.followDue = query.followDue
  else delete next.followDue
  router.replace({ path: route.path, query: next })
  search()
}

function clearFollowDue() {
  query.followDue = ''
  query.status = ''
  appliedQueryKey = '|'
  cleanRouteQuery('followDue', 'status')
  search()
}

/** 重置：条件回初始值，同时清掉 URL 上的筛选参数 */
function resetFilters() {
  appliedQueryKey = '|'
  cleanRouteQuery('followDue', 'status')
  reset()
}

// ---------- 数据加载 ----------

async function loadBrands() {
  brandOptions.value = (await getBrandOptions())?.data || []
}

async function loadSales() {
  const res = await pageEmployees({ role: ROLE.SALES, pageNum: 1, pageSize: 200 })
  salesOptions.value = res?.data?.records || []
}

async function onFormBrandChange(brandId) {
  form.intentModelId = ''
  formModelOptions.value = brandId ? (await getModelOptions(brandId))?.data || [] : []
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  Object.assign(form, deepClone(emptyForm))
  formModelOptions.value = []
  syncNextSplit()
  formVisible.value = true
}

function openEdit(row) {
  formMode.value = 'edit'
  editingId.value = row.id
  fillForm(row)
  formVisible.value = true
}

async function fillForm(row) {
  Object.assign(form, {
    name: row.name || '',
    gender: row.gender ?? 0,
    phone: row.phone || '',
    intentBrandId: row.intentBrandId || '',
    intentModelId: row.intentModelId || '',
    intentLevel: row.intentLevel || 'C',
    source: row.source,
    salesId: row.salesId || '',
    nextFollowTime:
      formatDate(row.nextFollowTime, true) === '-' ? '' : formatDate(row.nextFollowTime, true),
    remark: row.remark || ''
  })
  formModelOptions.value = row.intentBrandId
    ? (await getModelOptions(row.intentBrandId))?.data || []
    : []
  syncNextSplit()
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, deepClone(emptyForm))
  editingId.value = null
  formModelOptions.value = []
  syncNextSplit()
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (formMode.value === 'create') {
      await createCustomer(form)
      notify.success('客户创建成功')
    } else {
      await updateCustomer(editingId.value, form)
      notify.success('修改成功')
    }
    formVisible.value = false
    load()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function remove(row) {
  try {
    await confirmRun(
      `确认删除客户「${row.name}」？`,
      async () => {
        await deleteCustomer(row.id)
        notify.success('删除成功')
        reloadAfterRemove()
      },
      { title: '删除客户' }
    )
  } catch {
    // 拦截器已提示（如 4013 已关联订单不可删）
  }
}

function openView(row) {
  currentCustomerId.value = row.id
  currentCustomerName.value = row.name
  drawerVisible.value = true
}

function openAssign(row) {
  assignVisible.value = true
  assignCustomerId.value = row.id
  assignCustomerName.value = row.name
  assignSalesId.value = ''
}

async function submitAssign() {
  if (!assignSalesId.value) {
    notify.warning('请选择新归属销售')
    return
  }
  assignSubmitting.value = true
  try {
    await assignCustomer(assignCustomerId.value, assignSalesId.value)
    notify.success('归属已转移')
    assignVisible.value = false
    load()
  } catch {
    // 拦截器已提示
  } finally {
    assignSubmitting.value = false
  }
}

watch(
  () => [route.query.followDue, route.query.status, route.query.modelId],
  () => applyRouteQuery()
)

watch(
  () => route.query.action,
  () => handleActionQuery()
)

// 同一页面内再次点击首页卡片/消息（仅 query 变化，组件不重建）时打开对应客户详情
watch(
  () => route.query.customerId,
  () => syncRouteTarget()
)

// 消息落地 /customer/:id：路由参数变化时切换抽屉目标
watch(
  () => route.params.id,
  () => syncRouteTarget()
)

onMounted(() => {
  loadBrands()
  loadSales()
  // 首次进入：有深链参数则按参数查询，否则普通加载
  appliedQueryKey = '__init__'
  applyRouteQuery()
  handleActionQuery()
  syncRouteTarget()
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.table-card {
  &__alert {
    margin: 12px;
    width: auto;
  }
}

.state-block {
  :deep(.el-empty) {
    padding: 0;
  }
}

// 逾期行弱提示：浅红底 + 姓名前红点，不整行红字（避免表格噪点）
:deep(.is-overdue) {
  td {
    background-color: rgba(176, 114, 107, 0.045) !important;
  }
}

.overdue-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 5px;
  vertical-align: middle;
  background-color: $color-danger;
  border-radius: 50%;
}
</style>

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
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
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
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="name" label="姓名" width="100" show-overflow-tooltip />
        <el-table-column label="性别" width="60" align="center">
          <template #default="{ row }">{{ row.genderName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column label="意向车型" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.intentBrandName || '' }} {{ row.intentModelName || '' }}
            <span v-if="!row.intentModelName" class="text-muted">未指定</span>
          </template>
        </el-table-column>
        <el-table-column label="意向等级" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="levelTagType(row.intentLevel)" size="small">{{
              row.intentLevelName || row.intentLevel
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="100">
          <template #default="{ row }">{{ row.sourceName || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ row.statusName || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="归属销售" width="100">
          <template #default="{ row }">{{ row.salesName || '-' }}</template>
        </el-table-column>
        <el-table-column label="下次跟进" width="150">
          <template #default="{ row }">{{ formatDate(row.nextFollowTime, true) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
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

    <!-- 详情抽屉（客户页与消息落地共用） -->
    <CustomerDetailDrawer v-model="drawerVisible" :customer-id="activeCustomerId" />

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
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  pageCustomers,
  createCustomer,
  updateCustomer,
  deleteCustomer,
  assignCustomer
} from '@/api/customer'
import CustomerDetailDrawer from './components/CustomerDetailDrawer.vue'
import { getBrandOptions, getModelOptions } from '@/api/brandModel'
import { pageEmployees } from '@/api/employee'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { useSplitDateTime } from '@/composables/useSplitDateTime'
import { confirmRun, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone, formatDate, pickQuery } from '@/utils'
import { useUserStore } from '@/store/user'
import { DICT_CODE, ROLE } from '@/utils/constants'

const { options: genderOptions } = useDict(DICT_CODE.GENDER)
const { options: levelOptions } = useDict(DICT_CODE.INTENT_LEVEL)
const { options: sourceOptions } = useDict(DICT_CODE.CUSTOMER_SOURCE)
const { options: statusOptions } = useDict(DICT_CODE.CUSTOMER_STATUS)

const userStore = useUserStore()
const isAdmin = computed(() => userStore.role === ROLE.ADMIN)

const {
  tableData,
  loading,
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
  intentLevel: '',
  status: '',
  source: '',
  salesId: '',
  // 深链白名单参数（后端筛选参数待并行开发，先占位透传）
  followDue: '',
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

// 详情抽屉（公共组件，客户页与消息落地共用）
const drawerVisible = ref(false)
const activeCustomerId = ref('')

// 下次跟进时间拆成「日期 + 时分秒」两个控件（组合式函数，抽屉内同样复用）
const {
  date: nextDate,
  time: nextTime,
  sync: syncNextSplit
} = useSplitDateTime(form, 'nextFollowTime')

// 转移归属
const assignVisible = ref(false)
const assignSubmitting = ref(false)
const assignCustomerName = ref('')
const assignCustomerId = ref(null)
const assignSalesId = ref('')

function levelTagType(level) {
  return { H: 'danger', A: 'warning', B: 'primary', C: 'info' }[level] || 'info'
}

function statusTagType(status) {
  return { 1: 'primary', 2: 'success', 3: 'info' }[status] || 'info'
}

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
    nextFollowTime: formatDate(row.nextFollowTime, true),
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
  // 先设目标客户再打开抽屉，避免抽屉按上一个客户重复加载
  activeCustomerId.value = row.id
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

// ---------------- 深链参数：route.query 白名单 + /customer/:id 直达 ----------------
const route = useRoute()

/**
 * 首页卡片 / 消息落地使用的 query 白名单，白名单外的参数一律忽略。
 * `followDue`（跟进逾期筛选）、`modelId`（意向车型）的后端筛选参数与本轮改动并行开发，
 * 前端先把参数灌入查询条件并透传，后端就绪后无需再改页面。
 */
const ROUTE_QUERY_WHITELIST = ['status', 'followDue', 'modelId', 'customerId']

/** 客户状态合法值（1 跟进中 / 2 已成交 / 3 已流失） */
const CUSTOMER_STATUS = [1, 2, 3]

/** 把白名单参数灌入查询条件（非法值按未传处理） */
function applyRouteQuery() {
  const params = pickQuery(route.query, ROUTE_QUERY_WHITELIST)
  if (params.status !== undefined) {
    const status = Number(params.status)
    query.status = CUSTOMER_STATUS.includes(status) ? status : ''
  }
  if (params.followDue !== undefined) query.followDue = params.followDue
  if (params.modelId !== undefined) query.modelId = params.modelId
}

/**
 * 消息落地：/customer/:id（路由参数）或 ?customerId=（白名单）进入时自动打开对应客户详情。
 * 越权由抽屉内提示 + 拦截器统一弹错，不跳空白页。
 */
function syncRouteTarget() {
  const id = route.params.id || pickQuery(route.query, ['customerId']).customerId
  if (!id) return
  activeCustomerId.value = id
  drawerVisible.value = true
}

onMounted(() => {
  applyRouteQuery()
  syncRouteTarget()
  load()
  loadBrands()
  loadSales()
})

// 同一页面内再次点击首页卡片/消息（仅 query 变化，组件不重建）时重新筛选
watch(
  () => route.query,
  () => {
    applyRouteQuery()
    syncRouteTarget()
    pagination.pageNum = 1
    load()
  }
)

watch(
  () => route.params.id,
  () => syncRouteTarget()
)
</script>

<style scoped lang="scss">
/* 详情抽屉内的跟进区样式已随组件迁至 components/CustomerDetailDrawer.vue */
</style>

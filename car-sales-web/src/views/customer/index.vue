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

    <!-- 详情抽屉（客户信息 + 跟进记录） -->
    <el-drawer v-model="drawerVisible" :title="`客户详情 - ${detail?.name || ''}`" size="480px">
      <template v-if="detail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="姓名">{{ detail.name }}</el-descriptions-item>
          <el-descriptions-item label="性别">{{ detail.genderName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ detail.phone }}</el-descriptions-item>
          <el-descriptions-item label="意向车型">
            {{ detail.intentBrandName || '' }} {{ detail.intentModelName || '未指定' }}
          </el-descriptions-item>
          <el-descriptions-item label="意向等级">
            {{ detail.intentLevelName || detail.intentLevel }}
          </el-descriptions-item>
          <el-descriptions-item label="客户来源">{{
            detail.sourceName || '-'
          }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{
            detail.statusName || detail.status
          }}</el-descriptions-item>
          <el-descriptions-item label="归属销售">{{
            detail.salesName || '-'
          }}</el-descriptions-item>
          <el-descriptions-item label="下次跟进">{{
            formatDate(detail.nextFollowTime, true)
          }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{
            formatDate(detail.createTime, true)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="备注">{{
            detail.remark
          }}</el-descriptions-item>
        </el-descriptions>

        <!-- 跟进记录 -->
        <div class="follow-section">
          <div class="follow-section__header">
            <span class="follow-section__title">跟进记录</span>
            <el-button
              v-permission="[ROLE.ADMIN, ROLE.SALES]"
              type="primary"
              size="small"
              :icon="Plus"
              @click="toggleFollowForm"
            >
              新增跟进
            </el-button>
          </div>

          <el-form
            v-if="followFormVisible"
            ref="followFormRef"
            :model="followForm"
            :rules="followRules"
            class="follow-form"
            label-width="80px"
          >
            <el-form-item label="方式" prop="followWay">
              <el-select v-model="followForm.followWay" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="item in followWayOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="Number(item.value)"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="内容" prop="content">
              <el-input
                v-model="followForm.content"
                type="textarea"
                :rows="2"
                maxlength="1000"
                placeholder="跟进内容"
              />
            </el-form-item>
            <el-form-item label="下次跟进" prop="nextFollowTime">
              <el-date-picker
                v-model="followNextDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 150px"
              />
              <el-time-picker
                v-model="followNextTime"
                value-format="HH:mm:ss"
                placeholder="时分秒"
                style="width: 130px; margin-left: 8px"
              />
            </el-form-item>
            <el-form-item>
              <el-button
                type="primary"
                size="small"
                :loading="followSubmitting"
                @click="submitFollow"
              >
                提交
              </el-button>
              <el-button size="small" @click="toggleFollowForm">取消</el-button>
            </el-form-item>
          </el-form>

          <el-timeline v-if="followUps.length" class="follow-timeline">
            <el-timeline-item
              v-for="f in followUps"
              :key="f.id"
              :timestamp="formatDate(f.followTime, true)"
              placement="top"
            >
              <div class="follow-item">
                <el-tag size="small" type="info">{{ f.followWayName || f.followWay }}</el-tag>
                <span class="follow-item__sales">{{ f.salesName || '' }}</span>
              </div>
              <div class="follow-item__content">{{ f.content }}</div>
              <div v-if="f.nextFollowTime" class="follow-item__next text-muted">
                下次跟进：{{ formatDate(f.nextFollowTime, true) }}
              </div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无跟进记录" :image-size="60" />
        </div>
      </template>
    </el-drawer>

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
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  pageCustomers,
  getCustomer,
  createCustomer,
  updateCustomer,
  deleteCustomer,
  assignCustomer,
  listFollowUps,
  addFollowUp
} from '@/api/customer'
import { getBrandOptions, getModelOptions } from '@/api/brandModel'
import { pageEmployees } from '@/api/employee'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmDanger, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone, formatDate } from '@/utils'
import { useUserStore } from '@/store/user'
import { DICT_CODE, ROLE } from '@/utils/constants'

const { options: genderOptions } = useDict(DICT_CODE.GENDER)
const { options: levelOptions } = useDict(DICT_CODE.INTENT_LEVEL)
const { options: sourceOptions } = useDict(DICT_CODE.CUSTOMER_SOURCE)
const { options: statusOptions } = useDict(DICT_CODE.CUSTOMER_STATUS)
const { options: followWayOptions } = useDict(DICT_CODE.FOLLOW_WAY)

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
  salesId: ''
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
const detail = ref(null)
const followUps = ref([])
const followFormVisible = ref(false)
const followSubmitting = ref(false)
const followFormRef = ref(null)
const followForm = reactive({ followWay: '', content: '', nextFollowTime: '' })
const followRules = {
  followWay: [rules.required('请选择跟进方式', 'change')],
  content: [rules.required('请输入跟进内容')]
}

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
const {
  date: followNextDate,
  time: followNextTime,
  sync: syncFollowSplit
} = useSplitDateTime(followForm, 'nextFollowTime')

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
    await confirmDanger(`确认删除客户「${row.name}」？`, { title: '删除客户' })
  } catch {
    return
  }
  try {
    await deleteCustomer(row.id)
    notify.success('删除成功')
    reloadAfterRemove()
  } catch {
    // 拦截器已提示（如 4013 已关联订单不可删）
  }
}

async function openView(row) {
  drawerVisible.value = true
  followFormVisible.value = false
  await loadDetail(row.id)
}

async function loadDetail(id) {
  const res = await getCustomer(id)
  detail.value = res?.data || null
  await loadFollowUps(id)
}

async function loadFollowUps(customerId) {
  const res = await listFollowUps(customerId)
  followUps.value = res?.data || []
}

function toggleFollowForm() {
  followFormVisible.value = !followFormVisible.value
  if (followFormVisible.value) {
    Object.assign(followForm, { followWay: '', content: '', nextFollowTime: '' })
    syncFollowSplit()
  }
}

async function submitFollow() {
  const valid = await followFormRef.value.validate().catch(() => false)
  if (!valid) return

  followSubmitting.value = true
  try {
    await addFollowUp(detail.value.id, followForm)
    notify.success('跟进已登记')
    toggleFollowForm()
    await loadDetail(detail.value.id)
  } catch {
    // 拦截器已提示
  } finally {
    followSubmitting.value = false
  }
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

onMounted(() => {
  load()
  loadBrands()
  loadSales()
})
</script>

<style scoped lang="scss">
.follow-section {
  margin-top: 20px;

  &__header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
  }

  &__title {
    font-size: 14px;
    font-weight: 600;
    color: #303133;
  }
}

.follow-form {
  padding: 12px;
  margin-bottom: 12px;
  background-color: #f5f7fa;
  border-radius: 4px;
}

.follow-timeline {
  padding-left: 4px;
}

.follow-item {
  display: flex;
  align-items: center;
  gap: 8px;

  &__sales {
    font-size: 12px;
    color: #909399;
  }

  &__content {
    margin-top: 4px;
    font-size: 13px;
    line-height: 1.6;
    color: #303133;
    white-space: pre-wrap;
  }

  &__next {
    margin-top: 4px;
    font-size: 12px;
  }
}
</style>

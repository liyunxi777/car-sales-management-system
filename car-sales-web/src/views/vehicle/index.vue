<template>
  <div class="page-container">
    <!-- 库存汇总（库存查询视图突出展示，FR-4.2） -->
    <div
      v-if="stockSummary.length"
      class="summary-bar"
      :class="{ 'summary-bar--stock': isStockView }"
    >
      <span class="summary-bar__title">在库汇总</span>
      <el-tag
        v-for="item in stockSummary"
        :key="item.modelId"
        :type="isStockView ? 'warning' : 'info'"
        class="summary-bar__tag"
      >
        {{ item.brandName }} {{ item.modelName }}：{{ item.inStockCount }} 辆
      </el-tag>
    </div>

    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="品牌">
          <el-select
            v-model="query.brandId"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="onBrandChange"
          >
            <el-option v-for="b in brandOptions" :key="b.id" :label="b.brandName" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="车型">
          <el-select
            v-model="query.modelId"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="search"
          >
            <el-option v-for="m in modelOptions" :key="m.id" :label="m.modelName" :value="m.id" />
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
        <el-form-item label="VIN">
          <el-input
            v-model="query.vinCode"
            placeholder="车架号关键字"
            clearable
            style="width: 160px"
            @keyup.enter="search"
            @clear="search"
            @change="search"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 操作按钮区（库存查询视图为只读，不提供入库/编辑/删除） -->
    <div v-if="!isStockView" class="table-toolbar">
      <el-button
        v-permission="[ROLE.ADMIN, ROLE.STOCK]"
        type="primary"
        :icon="Plus"
        @click="openCreate"
      >
        新增入库
      </el-button>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="vinCode" label="VIN" min-width="150" show-overflow-tooltip />
        <el-table-column label="品牌 / 车型" min-width="150">
          <template #default="{ row }">
            {{ row.brandName || '-' }} {{ row.modelName || '' }}
          </template>
        </el-table-column>
        <el-table-column prop="color" label="颜色" width="90" />
        <el-table-column label="燃油 / 变速箱" width="110">
          <template #default="{ row }">
            {{ row.fuelTypeName || '-' }} / {{ row.gearboxTypeName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="指导价" width="110" align="right">
          <template #default="{ row }">{{ formatMoney(row.guidePrice) }}</template>
        </el-table-column>
        <el-table-column label="销售价" width="110" align="right">
          <template #default="{ row }">{{ formatMoney(row.salePrice) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ row.statusName || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="入库日期" width="110">
          <template #default="{ row }">{{ formatDate(row.inboundDate) }}</template>
        </el-table-column>
        <el-table-column label="操作" :width="isStockView ? 80 : 150" fixed="right">
          <template #default="{ row }">
            <div class="action-col">
              <el-button link type="primary" @click="openView(row)">详情</el-button>
              <el-button
                v-if="!isStockView"
                v-permission="[ROLE.ADMIN, ROLE.STOCK]"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-if="!isStockView"
                v-permission="[ROLE.ADMIN]"
                link
                type="danger"
                :disabled="row.status === 3"
                @click="remove(row)"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="emptyTitle"
            :description="emptyDesc"
            error-desc="车辆列表加载失败，请检查网络后重试"
            @retry="load"
          >
            <el-button v-if="isStockView" @click="goArchiveList">查看车辆档案</el-button>
            <el-button v-else-if="hasFilter" @click="reset">清空筛选</el-button>
            <el-button
              v-else
              v-permission="[ROLE.ADMIN, ROLE.STOCK]"
              type="primary"
              :icon="Plus"
              @click="openCreate"
            >
              新增入库
            </el-button>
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

    <!-- 新增 / 编辑 / 详情弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="dialogTitle"
      width="560px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px" :disabled="isView">
        <el-form-item label="品牌" prop="brandId">
          <el-select
            v-model="form.brandId"
            placeholder="请选择品牌"
            style="width: 100%"
            :disabled="isView || formMode === 'edit'"
            @change="onFormBrandChange"
          >
            <el-option v-for="b in brandOptions" :key="b.id" :label="b.brandName" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="车型" prop="modelId">
          <el-select v-model="form.modelId" placeholder="请选择车型" style="width: 100%">
            <el-option
              v-for="m in formModelOptions"
              :key="m.id"
              :label="m.modelName"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="VIN" prop="vinCode">
          <el-input
            v-model="form.vinCode"
            placeholder="17 位车架号"
            maxlength="17"
            :disabled="formMode !== 'create'"
          />
          <div v-if="formMode === 'edit'" class="text-muted vehicle-hint">VIN 创建后不可修改</div>
        </el-form-item>
        <el-form-item label="颜色" prop="color">
          <el-input v-model="form.color" placeholder="如：珍珠白" maxlength="32" />
        </el-form-item>
        <el-form-item label="燃油类型" prop="fuelType">
          <el-select v-model="form.fuelType" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="item in fuelOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="变速箱" prop="gearboxType">
          <el-select v-model="form.gearboxType" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="item in gearboxOptions"
              :key="item.value"
              :label="item.label"
              :value="Number(item.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="指导价" prop="guidePrice">
          <el-input-number
            v-model="form.guidePrice"
            :min="0"
            :precision="2"
            :step="1000"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="销售价" prop="salePrice">
          <el-input-number
            v-model="form.salePrice"
            :min="0"
            :precision="2"
            :step="1000"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="发动机号" prop="engineNo">
          <el-input v-model="form.engineNo" placeholder="选填" maxlength="32" />
        </el-form-item>
        <el-form-item label="生产日期" prop="produceDate">
          <el-date-picker
            v-model="form.produceDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选填"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="入库日期" prop="inboundDate">
          <el-date-picker
            v-model="form.inboundDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="请选择"
            style="width: 100%"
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
        <el-button @click="formVisible = false">{{ isView ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!isView" type="primary" :loading="submitting" @click="submitForm"
          >保存</el-button
        >
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 车辆档案 / 库存查询 双视图页（需求 5.2 / 5.4，FR-2.x / FR-4.x）。
 * - 车辆档案（/vehicle/list）：全量车辆 + 新增入库/编辑/删除；
 * - 库存查询（/vehicle/stock，meta.stockView）：默认筛「在库」、突出在库汇总、只读（仅详情）；
 * - 两路由共用本组件；「新车入库」不设独立菜单（录入档案即入库，FR-4.1）。
 * 权限：查询四角色；新增/编辑 ADMIN、STOCK；删除 ADMIN（后端双重校验）。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  pageVehicles,
  createVehicle,
  updateVehicle,
  deleteVehicle,
  getStockSummary
} from '@/api/vehicle'
import { getBrandOptions, getModelOptions } from '@/api/brandModel'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone, formatDate, formatMoney } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const route = useRoute()
const router = useRouter()

/**
 * 库存查询视图（路由 meta.stockView）：默认筛「在库」、突出汇总、只读（仅详情）。
 * 车辆档案视图：全量车辆 + 入库/编辑/删除。两路由共用本组件（FR-4.2 与 FR-2.x）。
 */
const isStockView = computed(() => route.meta.stockView === true)

const { options: statusOptions } = useDict(DICT_CODE.VEHICLE_STATUS)
const { options: fuelOptions } = useDict(DICT_CODE.FUEL_TYPE)
const { options: gearboxOptions } = useDict(DICT_CODE.GEARBOX_TYPE)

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
} = usePagination(pageVehicles, {
  brandId: '',
  modelId: '',
  status: isStockView.value ? 1 : '', // 库存查询默认「在库」（VehicleStatus 1）
  vinCode: ''
})

const hasFilter = computed(
  () => Boolean(query.brandId || query.modelId || query.vinCode) || query.status !== ''
)

const emptyTitle = computed(() => {
  if (isStockView.value) return '当前没有在库车辆'
  if (hasFilter.value) return '没有找到符合条件的车辆'
  return '还没有车辆档案'
})

const emptyDesc = computed(() => {
  if (isStockView.value) return '可切换车辆档案查看全部状态'
  if (hasFilter.value) return '试试调整品牌、车型、状态或 VIN 条件'
  return '新增入库后即可管理库存'
})

function goArchiveList() {
  router.push('/vehicle/list')
}

const stockSummary = ref([])
const brandOptions = ref([])
const modelOptions = ref([])

const formVisible = ref(false)
const formMode = ref('create') // create | edit | view
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)

const emptyForm = {
  brandId: '',
  modelId: '',
  vinCode: '',
  color: '',
  fuelType: '',
  gearboxType: '',
  guidePrice: null,
  salePrice: null,
  engineNo: '',
  produceDate: '',
  inboundDate: '',
  remark: ''
}
const form = reactive(deepClone(emptyForm))
const formModelOptions = ref([])

const isView = computed(() => formMode.value === 'view')
const dialogTitle = computed(() =>
  formMode.value === 'create' ? '新增入库' : formMode.value === 'edit' ? '编辑车辆' : '车辆详情'
)

const formRules = {
  brandId: [rules.required('请选择品牌', 'change')],
  modelId: [rules.required('请选择车型', 'change')],
  vinCode: [
    rules.required('请输入 VIN'),
    {
      pattern: /^[A-HJ-NPR-Z0-9]{17}$/,
      message: 'VIN 须为 17 位字母/数字，不含 I、O、Q',
      trigger: 'blur'
    }
  ],
  color: [rules.required('请输入颜色')],
  fuelType: [rules.required('请选择燃油类型', 'change')],
  gearboxType: [rules.required('请选择变速箱', 'change')],
  guidePrice: [rules.required('请输入指导价', 'change')],
  salePrice: [rules.required('请输入销售价', 'change')],
  inboundDate: [rules.required('请选择入库日期', 'change')]
}

function statusTagType(status) {
  return { 1: 'success', 2: 'warning', 3: 'danger', 4: 'info' }[status] || 'info'
}

async function loadBrands() {
  const res = await getBrandOptions()
  brandOptions.value = res?.data || []
}

/** 搜索区：品牌变化时重载车型下拉并清空车型筛选 */
async function onBrandChange(brandId) {
  query.modelId = ''
  modelOptions.value = brandId ? (await getModelOptions(brandId))?.data || [] : []
  // 变更即查询：切换品牌后自动刷新列表，无需再点查询按钮
  return search()
}

async function loadStockSummary() {
  const res = await getStockSummary()
  stockSummary.value = res?.data || []
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  Object.assign(form, deepClone(emptyForm), { inboundDate: today() })
  formModelOptions.value = []
  formVisible.value = true
}

function openEdit(row) {
  formMode.value = 'edit'
  editingId.value = row.id
  fillForm(row)
  formVisible.value = true
}

function openView(row) {
  formMode.value = 'view'
  editingId.value = row.id
  fillForm(row)
  formVisible.value = true
}

/** 用行数据填充表单（编辑/查看），并预载对应车型下拉 */
async function fillForm(row) {
  Object.assign(form, {
    brandId: row.brandId || '',
    modelId: row.modelId || '',
    vinCode: row.vinCode || '',
    color: row.color || '',
    fuelType: row.fuelType,
    gearboxType: row.gearboxType,
    guidePrice: row.guidePrice,
    salePrice: row.salePrice,
    engineNo: row.engineNo || '',
    produceDate: formatDate(row.produceDate),
    inboundDate: formatDate(row.inboundDate),
    remark: row.remark || ''
  })
  formModelOptions.value = row.brandId ? (await getModelOptions(row.brandId))?.data || [] : []
}

/** 表单：品牌变化时重载车型下拉 */
async function onFormBrandChange(brandId) {
  form.modelId = ''
  formModelOptions.value = brandId ? (await getModelOptions(brandId))?.data || [] : []
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, deepClone(emptyForm))
  editingId.value = null
  formModelOptions.value = []
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (formMode.value === 'create') {
      await createVehicle(form)
      notify.success('入库成功')
    } else {
      await updateVehicle(editingId.value, form)
      notify.success('修改成功')
    }
    formVisible.value = false
    load()
    loadStockSummary()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function remove(row) {
  try {
    await confirmRun(
      `确认删除该车辆档案（VIN：${row.vinCode}）？`,
      async () => {
        await deleteVehicle(row.id)
        notify.success('删除成功')
        reloadAfterRemove()
        loadStockSummary()
      },
      { title: '删除车辆' }
    )
  } catch {
    // 拦截器已提示（如 4012 已售不可删）
  }
}

function today() {
  const d = new Date()
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

onMounted(() => {
  load()
  loadBrands()
  loadStockSummary()
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.summary-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  padding: 12px 16px;
  margin-bottom: 12px;
  background-color: $card;
  border-radius: $radius;

  /* 库存查询视图：汇总条突出展示（FR-4.2 各车型在库数量汇总） */
  &--stock {
    padding: 16px;
    border: 1px solid $line;
    background: linear-gradient(180deg, $paper-2, $card);

    .summary-bar__title {
      font-size: 14px;
      color: $ink;
    }

    .summary-bar__tag {
      font-size: 13px;
      font-weight: 600;
    }
  }

  &__title {
    font-size: 13px;
    font-weight: 600;
    color: $ink-2;
  }

  &__tag {
    font-size: 12px;
  }
}

.vehicle-hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
}

.action-col {
  display: flex;
  flex-wrap: nowrap;
  gap: 8px;
  align-items: center;

  .el-button {
    margin: 0;
  }
}
</style>

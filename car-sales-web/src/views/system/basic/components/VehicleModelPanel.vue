<template>
  <div>
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="品牌">
          <el-select
            v-model="query.brandId"
            placeholder="全部"
            clearable
            filterable
            style="width: 180px"
            @change="search"
          >
            <el-option
              v-for="item in brandOptions"
              :key="item.id"
              :label="item.brandName"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="车型名称">
          <el-input
            v-model="query.keyword"
            placeholder="输入车型名称"
            clearable
            style="width: 200px"
            @keyup.enter="search"
            @clear="search"
            @change="search"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 130px"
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
      <el-button v-permission="[ROLE.ADMIN]" type="primary" :icon="Plus" @click="openCreate">
        新增车型
      </el-button>
      <span class="table-toolbar__right text-muted">被车辆档案引用的车型不可删除、不可改品牌</span>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="#" width="55" align="center" />
        <el-table-column prop="modelName" label="车型名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="brandName" label="所属品牌" min-width="120" show-overflow-tooltip />
        <el-table-column label="指导价（元）" min-width="180" align="right">
          <template #default="{ row }">
            <span v-if="row.priceMin != null || row.priceMax != null">
              {{ formatMoney(row.priceMin) }} ~ {{ formatMoney(row.priceMax) }}
            </span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="预警阈值" width="150" align="center">
          <template #default="{ row }">
            <span>{{ row.effectiveAlertMin }} ~ {{ row.effectiveAlertMax }}</span>
            <el-tag
              v-if="row.stockAlertMin == null || row.stockAlertMax == null"
              type="info"
              size="small"
              class="model-table__tag"
            >
              默认
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.statusName || (row.status === 1 ? '启用' : '停用') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="车辆引用" width="110" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.referenced" type="warning" size="small">
              已引用 {{ row.vehicleCount }}
            </el-tag>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'text-muted': !row.remark }">{{ row.remark || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column v-if="isAdmin" label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              :type="row.status === 1 ? 'warning' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-tooltip
              :disabled="!row.referenced"
              content="该车型已被车辆档案引用，只能停用"
              placement="top"
            >
              <span>
                <el-button link type="danger" :disabled="row.referenced" @click="removeModel(row)">
                  删除
                </el-button>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有找到符合条件的车型' : '还没有车型'"
            :description="hasFilter ? '试试调整品牌、车型名称或状态' : '新增车型后即可录入车辆档案'"
            error-desc="车型列表加载失败，请检查网络后重试"
            @retry="load"
          >
            <el-button v-if="hasFilter" @click="reset">清空筛选</el-button>
            <el-button
              v-else
              v-permission="[ROLE.ADMIN]"
              type="primary"
              :icon="Plus"
              @click="openCreate"
            >
              新增车型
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

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增车型' : '编辑车型'"
      width="620px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <el-form-item label="所属品牌" prop="brandId">
          <el-select
            v-model="form.brandId"
            placeholder="请选择品牌"
            filterable
            style="width: 100%"
            :disabled="formMode === 'edit' && editingReferenced"
          >
            <el-option
              v-for="item in brandOptions"
              :key="item.id"
              :label="item.brandName"
              :value="item.id"
            />
          </el-select>
          <div
            v-if="formMode === 'edit' && editingReferenced"
            class="text-muted model-dialog__hint"
          >
            该车型已被车辆档案引用，所属品牌不可修改
          </div>
        </el-form-item>
        <el-form-item label="车型名称" prop="modelName">
          <el-input v-model="form.modelName" placeholder="请输入车型名称" maxlength="64" />
        </el-form-item>
        <el-form-item label="指导价下限" prop="priceMin">
          <el-input v-model="form.priceMin" placeholder="选填，单位元" />
        </el-form-item>
        <el-form-item label="指导价上限" prop="priceMax">
          <el-input v-model="form.priceMax" placeholder="选填，单位元" />
        </el-form-item>
        <el-form-item label="预警下限" prop="stockAlertMin">
          <el-input-number
            v-model="form.stockAlertMin"
            :min="0"
            :step="1"
            controls-position="right"
            placeholder="选填"
          />
          <div class="text-muted model-dialog__hint">不填则使用系统默认值</div>
        </el-form-item>
        <el-form-item label="预警上限" prop="stockAlertMax">
          <el-input-number
            v-model="form.stockAlertMax"
            :min="0"
            :step="1"
            controls-position="right"
            placeholder="选填"
          />
          <div class="text-muted model-dialog__hint">不填则使用系统默认值</div>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            placeholder="选填"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 车型管理面板（FR-9.5 / FR-9.6 / FR-9.7）。
 * 契约：docs/api/04-品牌车型分类-接口契约.md §五。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  pageVehicleModels,
  createVehicleModel,
  updateVehicleModel,
  patchModelStatus,
  deleteVehicleModel,
  getBrandOptions
} from '@/api/brandModel'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { deepClone, formatMoney } from '@/utils'
import { rules } from '@/utils/validate'
import { DICT_CODE, ROLE } from '@/utils/constants'
import { useUserStore } from '@/store/user'
import ListState from '@/components/ListState.vue'

const props = defineProps({
  /** 父级 Tab 是否切到本面板，用于切回时刷新品牌下拉 */
  active: { type: Boolean, default: false }
})

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)

const { options: statusOptions } = useDict(DICT_CODE.ENABLE_STATUS)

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
} = usePagination(pageVehicleModels, { brandId: '', keyword: '', status: '' })

const hasFilter = computed(() => Boolean(query.brandId || query.keyword) || query.status !== '')

const brandOptions = ref([])
const formVisible = ref(false)
const formMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)
const editingReferenced = ref(false)

const emptyForm = {
  brandId: null,
  modelName: '',
  priceMin: '',
  priceMax: '',
  stockAlertMin: null,
  stockAlertMax: null,
  remark: ''
}
const form = reactive(deepClone(emptyForm))

const formRules = {
  brandId: [rules.required('请选择所属品牌', 'change')],
  modelName: [
    { required: true, message: '请输入车型名称', trigger: 'blur' },
    { max: 64, message: '车型名称长度不能超过 64 个字符', trigger: 'blur' }
  ],
  priceMin: rules.money(false),
  priceMax: rules.money(false)
}

/** 拉取启用品牌下拉；编辑时若当前品牌已停用，把它并回列表，避免选择框丢失当前值 */
async function loadBrandOptions() {
  try {
    const res = await getBrandOptions()
    brandOptions.value = Array.isArray(res.data) ? res.data : []
  } catch {
    brandOptions.value = []
  }
}

function ensureCurrentBrand(row) {
  if (row.brandId == null) return
  const exists = brandOptions.value.some(item => String(item.id) === String(row.brandId))
  if (!exists) {
    brandOptions.value = [{ id: row.brandId, brandName: row.brandName }, ...brandOptions.value]
  }
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  editingReferenced.value = false
  formVisible.value = true
}

function openEdit(row) {
  formMode.value = 'edit'
  editingId.value = row.id
  editingReferenced.value = Boolean(row.referenced)
  ensureCurrentBrand(row)
  Object.assign(form, {
    brandId: row.brandId ?? null,
    modelName: row.modelName || '',
    priceMin: row.priceMin ?? '',
    priceMax: row.priceMax ?? '',
    stockAlertMin: row.stockAlertMin ?? null,
    stockAlertMax: row.stockAlertMax ?? null,
    remark: row.remark || ''
  })
  formVisible.value = true
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, deepClone(emptyForm))
  editingId.value = null
  editingReferenced.value = false
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  // 区间大小关系：数据库有 CHECK 约束，但前端先拦截可读性更好（后端仍会二次校验）
  const pMin = form.priceMin === '' ? null : Number(form.priceMin)
  const pMax = form.priceMax === '' ? null : Number(form.priceMax)
  if (pMin != null && pMax != null && pMin > pMax) {
    notify.warning('指导价下限不能大于上限')
    return
  }
  if (
    form.stockAlertMin != null &&
    form.stockAlertMax != null &&
    form.stockAlertMin > form.stockAlertMax
  ) {
    notify.warning('预警下限不能大于上限')
    return
  }

  // 金额字段空字符串须转 null，否则后端 BigDecimal 反序列化会失败
  const payload = {
    brandId: form.brandId,
    modelName: form.modelName,
    priceMin: form.priceMin === '' ? null : form.priceMin,
    priceMax: form.priceMax === '' ? null : form.priceMax,
    stockAlertMin: form.stockAlertMin,
    stockAlertMax: form.stockAlertMax,
    remark: form.remark || null
  }

  submitting.value = true
  try {
    if (formMode.value === 'create') {
      await createVehicleModel(payload)
      notify.success('新增成功')
      pagination.pageNum = 1
    } else {
      await updateVehicleModel(editingId.value, payload)
      notify.success('修改成功')
    }
    formVisible.value = false
    load()
  } catch {
    // 错误提示已由 axios 拦截器统一处理（如 3009 同名、3016/3017 区间非法）
  } finally {
    submitting.value = false
  }
}

/** 停用/启用（与品牌状态互不影响） */
async function toggleStatus(row) {
  const disabling = row.status === 1
  try {
    await confirmRun(
      disabling ? `确认停用车型「${row.modelName}」？` : `确认启用车型「${row.modelName}」？`,
      async () => {
        await patchModelStatus(row.id, disabling ? 0 : 1)
        notify.success(disabling ? '已停用' : '已启用')
        load()
      },
      { title: disabling ? '停用车型' : '启用车型' }
    )
  } catch {
    // 拦截器已提示
  }
}

/** 删除车型（被车辆引用时后端返回 3013） */
async function removeModel(row) {
  try {
    await confirmRun(
      `确认删除车型「${row.modelName}」？删除后不可恢复。`,
      async () => {
        await deleteVehicleModel(row.id)
        notify.success('删除成功')
        reloadAfterRemove()
      },
      { title: '删除车型' }
    )
  } catch {
    // 拦截器已提示
  }
}

// 切回本面板时刷新品牌下拉，确保能看到 Brand 面板新建的品牌
watch(
  () => props.active,
  active => {
    if (active) loadBrandOptions()
  }
)

onMounted(() => {
  loadBrandOptions()
  load()
})
</script>

<style scoped lang="scss">
.model-table__tag {
  margin-left: 4px;
}

.model-dialog__hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
}
</style>

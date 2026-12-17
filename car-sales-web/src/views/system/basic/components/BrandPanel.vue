<template>
  <div>
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="品牌名称">
          <el-input
            v-model="query.keyword"
            placeholder="输入品牌名称"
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
        新增品牌
      </el-button>
      <span class="table-toolbar__right text-muted">品牌下有车型时不可删除，仅能停用</span>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="#" width="55" align="center" />
        <el-table-column prop="brandName" label="品牌名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="sortNo" label="排序号" width="90" align="center" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.statusName || (row.status === 1 ? '启用' : '停用') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="modelCount" label="车型数" width="90" align="center" />
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip>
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
              :disabled="row.modelCount <= 0"
              content="该品牌下仍有车型，请先删除车型"
              placement="top"
            >
              <span>
                <el-button
                  link
                  type="danger"
                  :disabled="row.modelCount > 0"
                  @click="removeBrand(row)"
                >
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
            :title="hasFilter ? '没有找到符合条件的品牌' : '还没有品牌'"
            :description="hasFilter ? '试试调整品牌名称或状态' : '新增品牌后即可维护旗下车型'"
            error-desc="品牌列表加载失败，请检查网络后重试"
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
              新增品牌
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
      :title="formMode === 'create' ? '新增品牌' : '编辑品牌'"
      width="520px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="品牌名称" prop="brandName">
          <el-input v-model="form.brandName" placeholder="请输入品牌名称" maxlength="64" />
        </el-form-item>
        <el-form-item label="排序号" prop="sortNo">
          <el-input-number v-model="form.sortNo" :min="0" :step="1" controls-position="right" />
          <div class="text-muted brand-dialog__hint">数字越小越靠前，缺省为 0</div>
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
 * 品牌管理面板（FR-9.4 / FR-9.6）。
 * 契约：docs/api/04-品牌车型分类-接口契约.md §四。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  pageBrands,
  createBrand,
  updateBrand,
  patchBrandStatus,
  deleteBrand
} from '@/api/brandModel'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { deepClone } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import { useUserStore } from '@/store/user'
import ListState from '@/components/ListState.vue'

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
} = usePagination(pageBrands, { keyword: '', status: '' })

const hasFilter = computed(() => Boolean(query.keyword) || query.status !== '')

const formVisible = ref(false)
const formMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)

const emptyForm = { brandName: '', sortNo: 0, remark: '' }
const form = reactive(deepClone(emptyForm))

const formRules = {
  brandName: [
    { required: true, message: '请输入品牌名称', trigger: 'blur' },
    { max: 64, message: '品牌名称长度不能超过 64 个字符', trigger: 'blur' }
  ]
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  formVisible.value = true
}

function openEdit(row) {
  formMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    brandName: row.brandName || '',
    sortNo: row.sortNo ?? 0,
    remark: row.remark || ''
  })
  formVisible.value = true
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, deepClone(emptyForm))
  editingId.value = null
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (formMode.value === 'create') {
      await createBrand(form)
      notify.success('新增成功')
      pagination.pageNum = 1
    } else {
      await updateBrand(editingId.value, form)
      notify.success('修改成功')
    }
    formVisible.value = false
    load()
  } catch {
    // 错误提示已由 axios 拦截器统一处理（如 3008 名称重复）
  } finally {
    submitting.value = false
  }
}

/** 停用/启用（FR-9.6：被车型引用后只能停用，不能删除） */
async function toggleStatus(row) {
  const disabling = row.status === 1
  try {
    await confirmRun(
      disabling
        ? `确认停用品牌「${row.brandName}」？停用不影响其下车型的启用状态。`
        : `确认启用品牌「${row.brandName}」？`,
      async () => {
        await patchBrandStatus(row.id, disabling ? 0 : 1)
        notify.success(disabling ? '已停用' : '已启用')
        load()
      },
      { title: disabling ? '停用品牌' : '启用品牌' }
    )
  } catch {
    // 拦截器已提示
  }
}

/** 删除品牌（其下有车型时后端返回 3012） */
async function removeBrand(row) {
  try {
    await confirmRun(
      `确认删除品牌「${row.brandName}」？删除后不可恢复。`,
      async () => {
        await deleteBrand(row.id)
        notify.success('删除成功')
        reloadAfterRemove()
      },
      { title: '删除品牌' }
    )
  } catch {
    // 拦截器已提示
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.brand-dialog__hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
}
</style>

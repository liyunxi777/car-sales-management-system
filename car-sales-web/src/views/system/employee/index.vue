<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            placeholder="姓名 / 账号"
            clearable
            style="width: 200px"
            @keyup.enter="search"
            @clear="search"
            @change="search"
          />
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="query.role"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="search"
          >
            <el-option
              v-for="item in roleOptions"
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
      <el-button type="primary" :icon="Plus" @click="openCreate">新增员工</el-button>
      <span class="table-toolbar__right text-muted">
        离职员工请置「停用」，系统不提供删除（保留历史数据关联）
      </span>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="#" width="55" align="center" />
        <el-table-column prop="name" label="姓名" min-width="100" show-overflow-tooltip />
        <el-table-column prop="account" label="登录账号" min-width="120" show-overflow-tooltip />
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            <el-tag :type="row.role === ROLE.ADMIN ? 'danger' : 'info'">
              {{ row.roleName || row.role }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column label="状态" width="140" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.statusName || (row.status === 1 ? '在职' : '停用') }}
            </el-tag>
            <el-tooltip v-if="row.locked" content="账号因连续登录失败被临时锁定，10 分钟后自动解除">
              <el-tag type="warning" size="small" class="employee-table__lock">锁定</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="待改密" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.mustChangePwd" type="warning" size="small">需改密</el-tag>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="lastLoginTime" label="最近登录" width="170">
          <template #default="{ row }">
            <span :class="{ 'text-muted': !row.lastLoginTime }">
              {{ row.lastLoginTime || '从未登录' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              :type="row.status === 1 ? 'warning' : 'success'"
              :disabled="!canOperate(row)"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button
              link
              type="primary"
              :disabled="!canOperate(row)"
              @click="openChangeRole(row)"
            >
              调岗
            </el-button>
            <el-button link type="danger" :disabled="!canOperate(row)" @click="resetPassword(row)">
              重置密码
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有找到符合条件的员工' : '还没有员工'"
            :description="hasFilter ? '试试调整关键词、角色或状态' : '新增员工后即可分配角色与账号'"
            error-desc="员工列表加载失败，请检查网络后重试"
            @retry="load"
          >
            <el-button v-if="hasFilter" @click="reset">清空筛选</el-button>
            <el-button v-else type="primary" :icon="Plus" @click="openCreate">新增员工</el-button>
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

    <!-- 新增 / 编辑表单 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增员工' : '编辑员工'"
      width="520px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" placeholder="请输入姓名" maxlength="32" />
        </el-form-item>
        <el-form-item label="登录账号" prop="account">
          <el-input
            v-model="form.account"
            placeholder="字母开头，3-32 位字母/数字/下划线"
            maxlength="32"
            :disabled="formMode === 'edit'"
          />
          <div v-if="formMode === 'edit'" class="text-muted employee-dialog__hint">
            账号是登录凭证与历史数据关联键，创建后不可修改
          </div>
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select
            v-model="form.role"
            placeholder="请选择角色"
            style="width: 100%"
            :disabled="formMode === 'edit'"
          >
            <el-option
              v-for="item in roleOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div v-if="formMode === 'edit'" class="text-muted employee-dialog__hint">
            调岗请使用列表中的「调岗」按钮，角色变更下一次请求即生效
          </div>
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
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

    <!-- 调岗 -->
    <el-dialog v-model="roleVisible" title="调整角色" width="420px" :close-on-click-modal="false">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="角色变更立即生效"
        description="服务端每次请求都会重新校验角色，该员工下一次操作即按新角色执行；其页面菜单需刷新后更新。"
        class="employee-dialog__alert"
      />
      <el-form label-width="80px">
        <el-form-item label="员工">
          <span>{{ current?.name }}（{{ current?.account }}）</span>
        </el-form-item>
        <el-form-item label="当前角色">
          <el-tag type="info">{{ current?.roleName || current?.role }}</el-tag>
        </el-form-item>
        <el-form-item label="新角色">
          <el-select v-model="newRole" placeholder="请选择角色" style="width: 100%">
            <el-option
              v-for="item in roleOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitRole">确认调岗</el-button>
      </template>
    </el-dialog>

    <!-- 初始密码展示 -->
    <el-dialog v-model="pwdVisible" :title="pwdTitle" width="440px" :close-on-click-modal="false">
      <el-alert type="success" :closable="false" show-icon :title="pwdTip" />
      <div class="employee-pwd">
        <span class="employee-pwd__label">初始密码</span>
        <code class="employee-pwd__value">{{ initialPassword }}</code>
        <el-button link type="primary" :icon="CopyDocument" @click="copyPassword">复制</el-button>
      </div>
      <div class="text-muted employee-dialog__hint">
        密码仅本次显示，请立即复制并告知本人。员工首次登录会被强制要求修改密码。
      </div>
      <template #footer>
        <el-button type="primary" @click="pwdVisible = false">我已记录</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 员工管理页（需求 5.9，FR-9.1 ~ FR-9.3）。
 *
 * 契约：docs/api/03-员工管理-接口契约.md
 * 权限：仅 ADMIN 可访问（路由 meta.roles 已限制，后端 @RequireRole 双重保障）。
 *
 * 本页刻意没有「删除」入口：FR-9.2 与 CLAUDE.md 3.5 要求离职置停用，
 * 历史订单/客户的归属人依赖员工 ID，删除会造成审计断裂。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { CopyDocument, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  pageEmployees,
  createEmployee,
  updateEmployee,
  patchEmployee,
  resetEmployeePassword
} from '@/api/employee'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { confirmRun, notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { deepClone } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import { useUserStore } from '@/store/user'
import ListState from '@/components/ListState.vue'

const userStore = useUserStore()

// 角色与状态的下拉选项统一取字典，不在前端硬编码名称（CLAUDE.md 2.5）
const { options: roleOptions } = useDict(DICT_CODE.ROLE)
const { options: statusOptions } = useDict(DICT_CODE.EMPLOYEE_STATUS)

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
} = usePagination(pageEmployees, { keyword: '', role: '', status: '' })

const hasFilter = computed(() => Boolean(query.keyword || query.role) || query.status !== '')

const formVisible = ref(false)
const formMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)
const current = ref(null)
const newRole = ref('')
const roleVisible = ref(false)
const pwdVisible = ref(false)
const pwdTitle = ref('')
const pwdTip = ref('')
const initialPassword = ref('')

const emptyForm = { name: '', account: '', role: '', phone: '', remark: '' }
const form = reactive(deepClone(emptyForm))

const formRules = {
  name: [rules.required('请输入员工姓名')],
  account: [
    rules.required('请输入登录账号'),
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_]{2,31}$/,
      message: '账号须以字母开头，由 3-32 位字母、数字或下划线组成',
      trigger: 'blur'
    }
  ],
  role: [rules.required('请选择员工角色', 'change')],
  phone: rules.phone()
}

/**
 * 是否允许对该行执行停用/调岗/重置密码。
 * 本人行禁用：后端会返回 1012，前端直接禁用按钮更直观（2.7：前端隐藏 + 后端拦截双重保障）。
 */
function canOperate(row) {
  return String(row.id) !== String(userStore.userId)
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  formVisible.value = true
}

function openEdit(row) {
  formMode.value = 'edit'
  editingId.value = row.id
  current.value = row
  // 账号与角色在编辑态禁用展示，但仍需带上以通过表单校验
  Object.assign(form, {
    name: row.name || '',
    account: row.account || '',
    role: row.role || '',
    phone: row.phone || '',
    remark: row.remark || ''
  })
  formVisible.value = true
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, deepClone(emptyForm))
  editingId.value = null
  current.value = null
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (formMode.value === 'create') {
      const res = await createEmployee(form)
      // 初始密码只在本次响应返回，弹窗提示管理员转告，不写入任何持久化存储
      showInitialPassword('员工创建成功', '新员工的初始密码如下', res.data?.initialPassword)
      notify.success('员工创建成功')
      formVisible.value = false
      // 新建的员工排在最前，回到第一页才能看到
      pagination.pageNum = 1
    } else {
      await updateEmployee(editingId.value, form)
      notify.success('修改成功')
      formVisible.value = false
    }
    load()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

/** 停用/启用（FR-9.2 离职置停用） */
async function toggleStatus(row) {
  const disabling = row.status === 1
  try {
    await confirmRun(
      disabling
        ? `确认停用「${row.name}（${row.account}）」？停用后该账号立即无法登录。`
        : `确认启用「${row.name}（${row.account}）」？`,
      async () => {
        await patchEmployee(row.id, { status: disabling ? 0 : 1 })
        notify.success(disabling ? '已停用' : '已启用')
        load()
      },
      { title: disabling ? '停用员工' : '启用员工' }
    )
  } catch {
    // 拦截器已提示（如 1011 最后一名管理员）
  }
}

function openChangeRole(row) {
  current.value = row
  newRole.value = ''
  roleVisible.value = true
}

/** 调岗（FR-9.3 角色变更立即生效） */
async function submitRole() {
  if (!newRole.value) {
    ElMessage.warning('请选择新角色')
    return
  }
  if (newRole.value === current.value?.role) {
    ElMessage.warning('新角色与当前角色相同')
    return
  }

  // 确认框里展示角色中文名而不是编码，字典未加载完时降级显示编码
  const targetRoleName =
    roleOptions.value.find(item => item.value === newRole.value)?.label || newRole.value

  submitting.value = true
  try {
    const done = await confirmRun(
      `确认将「${current.value.name}」的角色调整为「${targetRoleName}」？变更后其权限立即生效。`,
      () => patchEmployee(current.value.id, { role: newRole.value }),
      { title: '调整角色' }
    )
    if (!done) return
    notify.success('调岗成功')
    roleVisible.value = false
    load()
  } catch {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

/** 重置密码：被重置者旧 token 立即失效 */
async function resetPassword(row) {
  try {
    await confirmRun(
      `确认将「${row.name}（${row.account}）」的密码重置为初始密码？该员工当前的登录状态会立即失效，需重新登录。`,
      async () => {
        const res = await resetEmployeePassword(row.id)
        showInitialPassword(
          '密码已重置',
          `「${row.name}」的新初始密码如下`,
          res.data?.initialPassword
        )
      },
      { title: '重置密码' }
    )
  } catch {
    // 拦截器已提示
  }
}

function showInitialPassword(title, tip, password) {
  pwdTitle.value = title
  pwdTip.value = tip
  initialPassword.value = password || ''
  pwdVisible.value = true
}

/** 复制初始密码，避免管理员手抄出错 */
async function copyPassword() {
  try {
    await navigator.clipboard.writeText(initialPassword.value)
    notify.success('已复制到剪贴板')
  } catch {
    // 非 HTTPS 或旧浏览器下剪贴板 API 不可用，提示手动复制
    ElMessage.warning('当前环境不支持自动复制，请手动选择密码文本复制')
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.employee-table__lock {
  margin-left: 4px;
}

.employee-dialog__hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
}

.employee-dialog__alert {
  margin-bottom: 16px;
}

.employee-pwd {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 12px;
  margin: 12px 0;
  background-color: $paper;
  border-radius: $radius;

  &__label {
    font-size: 13px;
    color: $ink-2;
  }

  &__value {
    padding: 2px 10px;
    font-family: Consolas, Monaco, monospace;
    font-size: 16px;
    font-weight: 600;
    color: $color-primary;
    letter-spacing: 1px;
    user-select: all;
    background-color: $card;
    border: 1px dashed $line;
    border-radius: 3px;
  }
}
</style>

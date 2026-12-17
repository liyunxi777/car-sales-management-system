<template>
  <el-drawer
    :model-value="modelValue"
    size="480px"
    :close-on-click-modal="false"
    @update:model-value="val => emit('update:modelValue', val)"
    @closed="onDrawerClosed"
  >
    <template #header>
      <div class="drawer-head">
        <span class="drawer-head__title">客户详情 · {{ detail?.name || customerName || '' }}</span>
        <el-tag v-if="detail" :type="statusTagType(detail.status)" size="small">
          {{ detail.statusName || detail.status }}
        </el-tag>
        <el-tag v-if="overdueDays > 0" class="tag-overdue" size="small">
          逾期 {{ overdueDays }} 天
        </el-tag>
      </div>
    </template>

    <!-- 来自消息提示条（界面规格 §7.2 / §7.3）：详情加载失败时仍保留 -->
    <div v-if="fromMsgVisible" class="from-msg" role="status">
      <el-icon class="from-msg__icon"><Bell /></el-icon>
      <div class="from-msg__body">
        <div class="from-msg__main">
          <span class="from-msg__label">{{ fromMsgLabel }}</span>
          <span v-if="msgTitle" class="from-msg__title">· {{ msgTitle }}</span>
        </div>
      </div>
      <div class="from-msg__actions">
        <el-button link type="primary" @click="goMessageCenter">查看消息中心</el-button>
        <button
          type="button"
          class="from-msg__close"
          aria-label="关闭消息提示"
          @click="closeFromMsg"
        >
          <el-icon><Close /></el-icon>
        </button>
      </div>
    </div>

    <!-- 详情加载：先占位，避免抽屉空白 -->
    <el-skeleton v-if="detailLoading" :rows="6" animated />

    <!-- 详情失败：保留重试，不与空态混用 -->
    <div v-else-if="detailError" class="state-block">
      <el-icon class="state-block__icon"><WarningFilled /></el-icon>
      <div class="state-block__title">客户详情加载失败</div>
      <div class="state-block__desc">请检查网络后重试</div>
      <div class="state-block__actions">
        <el-button type="primary" :icon="Refresh" @click="loadAll(customerId)">重试</el-button>
      </div>
    </div>

    <template v-else-if="detail">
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
        <el-descriptions-item label="客户来源">{{ detail.sourceName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{
          detail.statusName || detail.status
        }}</el-descriptions-item>
        <el-descriptions-item label="归属销售">{{ detail.salesName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="下次跟进">
          <span :class="{ 'text-danger': overdueDays > 0 }">
            {{ formatDate(detail.nextFollowTime, true) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">
          {{ formatDate(detail.createTime, true) }}
        </el-descriptions-item>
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

        <el-skeleton v-if="followLoading && !followUps.length" :rows="3" animated />

        <div v-else-if="followError" class="follow-error">
          <span>跟进记录加载失败</span>
          <el-button link type="primary" @click="loadFollowUps">重试</el-button>
        </div>

        <el-timeline v-else-if="followUps.length" class="follow-timeline">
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

    <template #footer>
      <div class="drawer-footer">
        <span v-if="canCreateOrder" class="drawer-footer__hint">将自动带入客户信息</span>
        <div class="drawer-footer__actions">
          <el-button @click="emit('update:modelValue', false)">关闭</el-button>
          <el-button v-if="canCreateOrder" type="primary" :icon="Plus" @click="goCreateOrder">
            为客户开单
          </el-button>
        </div>
      </div>
    </template>
  </el-drawer>
</template>

<script setup>
/**
 * 客户详情抽屉（列表页与后续 /customer/:id 深链共用）。
 *
 * 结构：页头（姓名 + 状态 + 逾期标签）/ 客户信息 / 跟进记录（时间线 + 新增表单）/ 底部固定操作栏。
 * 「为客户开单」仅对 SALES 且为本人客户展示：ADMIN 无创建订单权限（后端仅 SALES），
 * 不显示按钮，避免点击后报错。点击后关闭抽屉并带客户信息跳订单页（预填由订单页承接，
 * 本组件不直接写订单表单，避免与订单页并行改动冲突）。
 */
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, Close, Plus, Refresh, WarningFilled } from '@element-plus/icons-vue'
import { getCustomer, listFollowUps, addFollowUp } from '@/api/customer'
import { useDict } from '@/composables/useDict'
import { notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { formatDate } from '@/utils'
import { useUserStore } from '@/store/user'
import { DICT_CODE, ROLE } from '@/utils/constants'

const props = defineProps({
  /** 抽屉可见性（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 客户 ID */
  customerId: { type: [Number, String], default: null },
  /** 列表行上的姓名，详情未返回时用于页头占位 */
  customerName: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue', 'changed'])

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { options: followWayOptions } = useDict(DICT_CODE.FOLLOW_WAY)

// ---------------- 「来自消息」提示条（界面规格 §7.2 / §7.3） ----------------
const fromMsgDismissed = ref(false)
const fromMsgVisible = computed(() => route.query.fromMsg === '1' && !fromMsgDismissed.value)
const msgTitle = computed(() => {
  const raw = route.query.msgTitle
  return (Array.isArray(raw) ? raw[0] : raw) || ''
})
const fromMsgLabel = computed(() => (msgTitle.value ? '来自消息' : '来自消息提醒'))

/** 去掉提示条相关参数，保留 id 等业务参数 */
function queryWithoutMsg() {
  const next = { ...route.query }
  ;['fromMsg', 'msgId', 'msgTitle'].forEach(key => delete next[key])
  return next
}

/** 关闭提示条：本次停留不再出现，刷新也不出现（URL 参数一并清理） */
function closeFromMsg() {
  fromMsgDismissed.value = true
  router.replace({ path: route.path, query: queryWithoutMsg() })
}

function goMessageCenter() {
  router.push('/messages')
}

/** 在 /customer/:id 关闭抽屉后回到列表页，避免停留在空白详情路由 */
function onDrawerClosed() {
  if (route.name === 'CustomerDetail') {
    router.replace({ path: '/customer/list', query: queryWithoutMsg() })
  }
}

watch(
  () => props.modelValue,
  visible => {
    if (visible) fromMsgDismissed.value = false
  }
)

const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref(false)

const followUps = ref([])
const followLoading = ref(false)
const followError = ref(false)

const followFormVisible = ref(false)
const followSubmitting = ref(false)
const followFormRef = ref(null)
const followForm = reactive({ followWay: '', content: '', nextFollowTime: '' })
const followNextDate = ref('')
const followNextTime = ref('')
const followRules = {
  followWay: [rules.required('请选择跟进方式', 'change')],
  content: [rules.required('请输入跟进内容')]
}

/** 下次跟进拆成「日期 + 时分秒」两个控件，选择结果拼回 nextFollowTime */
watch([followNextDate, followNextTime], ([d, t]) => {
  followForm.nextFollowTime = d ? `${d} ${t || '00:00:00'}` : ''
})

function statusTagType(status) {
  return { 1: 'primary', 2: 'success', 3: 'info' }[status] || 'info'
}

/** 逾期天数（仅跟进中参与计算；已成交/已流失永不标逾期） */
const overdueDays = computed(() => {
  const row = detail.value
  if (!row || row.status !== 1) return 0
  const text = formatDate(row.nextFollowTime, true)
  if (text === '-') return 0
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const target = new Date(`${text.slice(0, 10)}T00:00:00`)
  const days = Math.round((today.getTime() - target.getTime()) / 86400000)
  return days > 0 ? days : 0
})

/** 仅 SALES 且为本人客户可开单；ADMIN 后端无创建订单权限 */
const canCreateOrder = computed(() => {
  const row = detail.value
  if (userStore.role !== ROLE.SALES || !row) return false
  return String(row.salesId ?? '') === String(userStore.userId)
})

async function loadAll(id) {
  if (!id) return
  detail.value = null
  detailError.value = false
  detailLoading.value = true
  followUps.value = []
  followError.value = false
  followFormVisible.value = false
  try {
    const res = await getCustomer(id)
    detail.value = res?.data || null
  } catch {
    // 拦截器已提示，这里只区分「详情失败」与「跟进记录失败」
    detailError.value = true
  } finally {
    detailLoading.value = false
  }
  if (!detailError.value) await loadFollowUps()
}

async function loadFollowUps() {
  if (!props.customerId) return
  followLoading.value = true
  followError.value = false
  try {
    const res = await listFollowUps(props.customerId)
    followUps.value = res?.data || []
  } catch {
    followError.value = true
  } finally {
    followLoading.value = false
  }
}

function toggleFollowForm() {
  followFormVisible.value = !followFormVisible.value
  if (followFormVisible.value) {
    Object.assign(followForm, { followWay: '', content: '', nextFollowTime: '' })
    followNextDate.value = ''
    followNextTime.value = ''
  }
}

async function submitFollow() {
  const valid = await followFormRef.value.validate().catch(() => false)
  if (!valid) return

  followSubmitting.value = true
  try {
    await addFollowUp(detail.value.id, followForm)
    notify.success('跟进已登记')
    followFormVisible.value = false
    await loadAll(detail.value.id)
    // 新增跟进会回写客户下次跟进时间，通知列表刷新
    emit('changed')
  } catch {
    // 拦截器已提示
  } finally {
    followSubmitting.value = false
  }
}

/** 为客户开单：只经路由 query 传递，订单页负责预填（本任务不改订单页） */
function goCreateOrder() {
  const row = detail.value
  if (!row) return
  emit('update:modelValue', false)
  router.push({
    path: '/order/list',
    query: {
      action: 'create',
      customerId: String(row.id),
      customerName: row.name,
      customerPhone: row.phone,
      from: 'customer'
    }
  })
}

watch(
  () => [props.modelValue, props.customerId],
  ([visible, id], oldValue) => {
    const wasVisible = oldValue?.[0]
    if (visible && (id || id === 0)) {
      // 同一客户重复打开或换了客户都重新拉取，不复用上一次的失败态
      if (!wasVisible || oldValue?.[1] !== id) loadAll(id)
    }
    if (!visible) {
      detail.value = null
      detailError.value = false
      followUps.value = []
      followError.value = false
      followFormVisible.value = false
    }
  },
  { immediate: true }
)
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.drawer-head {
  display: flex;
  gap: 8px;
  align-items: center;

  &__title {
    font-size: 15px;
    font-weight: 600;
    color: $ink;
  }
}

.drawer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;

  &__hint {
    font-size: 12px;
    color: $ink-2;
  }

  &__actions {
    display: flex;
    gap: 8px;
    margin-left: auto;
  }
}

.follow-section {
  margin-top: 20px;

  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 12px;
  }

  &__title {
    font-size: 14px;
    font-weight: 600;
    color: $ink;
  }
}

.follow-form {
  padding: 12px;
  margin-bottom: 12px;
  background-color: $paper-2;
  border: 1px solid $line;
  border-radius: $radius;
}

.follow-error {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 10px 12px;
  font-size: 12px;
  color: $ink-2;
  background-color: $paper-2;
  border: 1px dashed $line;
  border-radius: $radius;
}

.follow-timeline {
  padding-left: 4px;
}

.follow-item {
  display: flex;
  gap: 8px;
  align-items: center;

  &__sales {
    font-size: 12px;
    color: $muted;
  }

  &__content {
    margin-top: 4px;
    font-size: 13px;
    line-height: 1.6;
    color: $ink;
    white-space: pre-wrap;
  }

  &__next {
    margin-top: 4px;
    font-size: 12px;
  }
}
</style>

<template>
  <el-drawer v-model="visible" :title="drawerTitle" size="480px" @closed="onClosed">
    <el-skeleton v-if="loading" :rows="8" animated />

    <!-- 越权 / 不存在 / 加载失败：给明确提示，不留空白页 -->
    <el-empty v-else-if="errorText" :description="errorText" :image-size="72">
      <div class="text-muted drawer-tip">如确认有权限，请联系管理员核对该客户是否已删除。</div>
    </el-empty>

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
</template>

<script setup>
/**
 * 客户详情抽屉（客户档案页与消息落地页共用）。
 *
 * 行为与抽取前客户页抽屉一致：客户资料 + 跟进记录时间线 + 新增跟进；
 * 参数化后由父级通过 `v-model` + `customer-id` 控制打开对象。
 *
 * 权限（CLAUDE.md 1.4 / 需求 3.2）：
 * - `STOCK` 不得请求 `/customers/{id}/follow-ups`（会 403），详情 VO 已内嵌 `followUps`，
 *   该角色直接用内嵌数据渲染；
 * - 详情本身越权/不存在时在抽屉内给出提示，不留空白页（错误提示已由 axios 拦截器统一弹出）。
 */
import { computed, reactive, ref, watch } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { getCustomer, listFollowUps, addFollowUp } from '@/api/customer'
import { useDict } from '@/composables/useDict'
import { useSplitDateTime } from '@/composables/useSplitDateTime'
import { notify } from '@/utils/ui'
import { rules } from '@/utils/validate'
import { formatDate } from '@/utils'
import { useUserStore } from '@/store/user'
import { DICT_CODE, ROLE } from '@/utils/constants'

const props = defineProps({
  /** 抽屉显隐（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 目标客户 ID；为空时不加载 */
  customerId: { type: [String, Number], default: '' }
})
const emit = defineEmits(['update:modelValue'])

const { options: followWayOptions } = useDict(DICT_CODE.FOLLOW_WAY)
const userStore = useUserStore()

/** 跟进记录查询权限：STOCK 不在允许名单内 */
const canQueryFollowUps = computed(() => userStore.hasRole([ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]))

const visible = computed({
  get: () => props.modelValue,
  set: value => emit('update:modelValue', value)
})

const loading = ref(false)
const errorText = ref('')
const detail = ref(null)
const followUps = ref([])

const drawerTitle = computed(() =>
  detail.value?.name ? `客户详情 - ${detail.value.name}` : '客户详情'
)

// ---------------- 跟进表单 ----------------
const followFormVisible = ref(false)
const followSubmitting = ref(false)
const followFormRef = ref(null)
const followForm = reactive({ followWay: '', content: '', nextFollowTime: '' })
const followRules = {
  followWay: [rules.required('请选择跟进方式', 'change')],
  content: [rules.required('请输入跟进内容')]
}
const {
  date: followNextDate,
  time: followNextTime,
  sync: syncFollowSplit
} = useSplitDateTime(followForm, 'nextFollowTime')

/** 加载客户详情；越权/不存在时转成抽屉内提示 */
async function loadDetail(id) {
  loading.value = true
  errorText.value = ''
  detail.value = null
  followUps.value = []
  let loaded = false
  try {
    const res = await getCustomer(id)
    const data = res?.data || null
    if (!data) {
      errorText.value = '未找到该客户'
      return
    }
    detail.value = data
    loaded = true
  } catch (err) {
    const status = err?.response?.status
    errorText.value =
      status === 403
        ? '无权限查看该客户详情'
        : status === 404
          ? '客户不存在或已被删除'
          : '客户详情加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
  // 跟进记录单独加载：失败不让客户资料一起消失（错误提示已由拦截器弹出）
  if (loaded) {
    try {
      await loadFollowUps(id)
    } catch {
      followUps.value = detail.value?.followUps || []
    }
  }
}

async function loadFollowUps(customerId) {
  if (!canQueryFollowUps.value) {
    // STOCK：不能调跟进记录接口，用详情 VO 内嵌的 followUps
    followUps.value = detail.value?.followUps || []
    return
  }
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
    followFormVisible.value = false
    await loadDetail(detail.value.id)
  } catch {
    // 拦截器已提示
  } finally {
    followSubmitting.value = false
  }
}

function onClosed() {
  detail.value = null
  followUps.value = []
  errorText.value = ''
  followFormVisible.value = false
  followFormRef.value?.clearValidate()
}

// 打开或切换客户时重新加载（父级通常先设置 customerId 再打开抽屉）
watch(
  () => [props.modelValue, props.customerId],
  ([open, id]) => {
    if (open && id !== '' && id !== null && id !== undefined) loadDetail(id)
  },
  { immediate: true }
)
</script>

<style scoped lang="scss">
.drawer-tip {
  margin-top: 8px;
  font-size: 12px;
}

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

<template>
  <div class="profile-page">
    <!-- 身份横幅（黑金） -->
    <div class="profile-hero">
      <div class="profile-hero__mark"><span></span></div>
      <div class="profile-hero__info">
        <div class="profile-hero__name">{{ userStore.userName || '—' }}</div>
        <div class="profile-hero__meta">
          <el-tag class="profile-hero__role" size="small" effect="dark">{{ roleLabel }}</el-tag>
          <span class="profile-hero__item">账号 {{ userStore.userInfo?.account || '—' }}</span>
          <span v-if="userStore.userInfo?.phone" class="profile-hero__item">
            电话 {{ userStore.userInfo.phone }}
          </span>
        </div>
      </div>
    </div>

    <div class="profile-grid">
      <!-- 基本信息（FR-8.1） -->
      <el-card class="profile-card" shadow="never">
        <template #header>
          <div class="profile-card__header">
            <span class="profile-card__title">基本信息</span>
          </div>
        </template>

        <ul class="profile-info">
          <li class="profile-info__row">
            <span class="profile-info__label">姓名</span>
            <span class="profile-info__value">{{ userStore.userName || '—' }}</span>
          </li>
          <li class="profile-info__row">
            <span class="profile-info__label">账号</span>
            <span class="profile-info__value">{{ userStore.userInfo?.account || '—' }}</span>
          </li>
          <li class="profile-info__row">
            <span class="profile-info__label">角色</span>
            <span class="profile-info__value">{{ roleLabel }}</span>
          </li>
          <li class="profile-info__row">
            <span class="profile-info__label">联系电话</span>
            <span class="profile-info__value">{{ userStore.userInfo?.phone || '—' }}</span>
          </li>
        </ul>
      </el-card>

      <!-- 修改密码（FR-8.2） -->
      <el-card class="profile-card" shadow="never">
        <template #header>
          <div class="profile-card__header">
            <span class="profile-card__title">修改密码</span>
            <el-tag v-if="isForced" type="warning" size="small">需要修改密码</el-tag>
          </div>
        </template>

        <el-alert
          v-if="isForced"
          class="profile-card__alert"
          type="warning"
          show-icon
          :closable="false"
          title="首次登录或密码已被重置，请先修改密码。"
        />

        <el-form
          ref="formRef"
          v-loading="loading"
          :model="form"
          :rules="rules"
          label-width="96px"
          class="profile-form"
          @submit.prevent="onSubmit"
        >
          <el-form-item label="原密码" prop="oldPassword">
            <el-input
              v-model="form.oldPassword"
              type="password"
              show-password
              autocomplete="current-password"
              placeholder="请输入当前密码"
            />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input
              v-model="form.newPassword"
              type="password"
              show-password
              autocomplete="new-password"
              placeholder="请输入新密码（至少 8 位）"
            />
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirmPassword">
            <el-input
              v-model="form.confirmPassword"
              type="password"
              show-password
              autocomplete="new-password"
              placeholder="请再次输入新密码"
              @keyup.enter="onSubmit"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="loading" @click="onSubmit">确认修改</el-button>
            <el-button v-if="!isForced" class="profile-form__cancel" @click="onCancel">
              取消
            </el-button>
            <span class="profile-form__tip">修改成功后需使用新密码重新登录</span>
          </el-form-item>
        </el-form>
      </el-card>
    </div>
  </div>
</template>

<script setup>
/**
 * 个人中心（需求 5.8）。
 *
 * - FR-8.1：展示本人基本信息（姓名、账号、角色、联系电话）；
 * - FR-8.2：修改本人密码（同 FR-1.5），成功后清登录态跳登录页，支持 forcePwd=1 强制改密；
 * - 样式对齐黑金设计语言：曜石黑身份横幅 + 香槟金菱形标 + 米纸白双卡片。
 */
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { ROLE_NAME } from '@/utils/constants'
import { PASSWORD_MIN_LENGTH } from '@/utils/validate'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 首次登录或被重置密码时，路由守卫会带 forcePwd=1 跳到这里 */
const isForced = computed(() => route.query.forcePwd === '1')

const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '—')

const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

function validateConfirm(_rule, value, callback) {
  if (!value) {
    callback(new Error('请再次输入新密码'))
    return
  }
  if (value !== form.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
    return
  }
  callback()
}

const rules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    {
      min: PASSWORD_MIN_LENGTH,
      message: `新密码长度不能少于 ${PASSWORD_MIN_LENGTH} 位`,
      trigger: 'blur'
    }
  ],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }]
}

async function onSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.updatePassword({
      oldPassword: form.oldPassword,
      newPassword: form.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    // 后端 token_version + 1，旧 token 立即失效，必须清本地登录态
    userStore.clearLoginState()
    await router.replace('/login')
  } catch {
    // 请求封装已统一提示错误，这里保留表单让用户重试
  } finally {
    loading.value = false
  }
}

function onCancel() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.replace('/dashboard')
  }
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.profile-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

// ---------- 身份横幅（曜石黑 + 香槟金） ----------
.profile-hero {
  display: flex;
  gap: 22px;
  align-items: center;
  padding: 32px 36px;
  background:
    radial-gradient(640px 220px at 88% -30%, rgba(201, 169, 106, 0.16), transparent 62%),
    linear-gradient(135deg, $obsidian 0%, $obsidian-2 58%, #12161b 100%);
  border: 1px solid rgba(201, 169, 106, 0.22);
  border-radius: 8px;
  box-shadow: 0 12px 32px rgba(15, 18, 22, 0.18);

  &__mark {
    display: flex;
    flex-shrink: 0;
    align-items: center;
    justify-content: center;
    width: 56px;
    height: 56px;
    border: 1px solid rgba(201, 169, 106, 0.65);
    border-radius: 4px;
    background: linear-gradient(135deg, rgba(201, 169, 106, 0.18), rgba(201, 169, 106, 0.02));
    transform: rotate(45deg);

    span {
      width: 14px;
      height: 14px;
      background: $gold;
      border-radius: 2px;
      box-shadow: 0 0 14px rgba(201, 169, 106, 0.55);
      transform: rotate(-45deg);
    }
  }

  &__info {
    min-width: 0;
  }

  &__name {
    font-size: 22px;
    font-weight: 600;
    color: #f1e6cc;
    letter-spacing: 2px;
  }

  &__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 16px;
    align-items: center;
    margin-top: 10px;
  }

  &__role {
    background: rgba(201, 169, 106, 0.18);
    border-color: rgba(201, 169, 106, 0.5);
    color: $gold-soft;
  }

  &__item {
    font-size: 13px;
    color: $sidebar-text;
    letter-spacing: 0.5px;
  }
}

// ---------- 双卡片布局 ----------
.profile-grid {
  display: grid;
  grid-template-columns: minmax(280px, 360px) minmax(360px, 520px);
  gap: 20px;
  align-items: start;

  @media (max-width: 960px) {
    grid-template-columns: 1fr;
  }
}

.profile-card {
  border: 1px solid $line;
  border-radius: 8px;

  :deep(.el-card__header) {
    padding: 16px 22px;
    border-bottom: 1px solid $line-soft;
    background: linear-gradient(180deg, #fdfcf9, $card);
  }

  :deep(.el-card__body) {
    padding: 22px;
  }

  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__title {
    position: relative;
    padding-left: 12px;
    font-size: 15px;
    font-weight: 600;
    color: $ink;
    letter-spacing: 1px;

    &::before {
      position: absolute;
      top: 2px;
      bottom: 2px;
      left: 0;
      width: 3px;
      content: '';
      background: linear-gradient(180deg, $gold, $gold-deep);
      border-radius: 2px;
    }
  }

  &__alert {
    margin-bottom: 18px;
    border-color: rgba(201, 169, 106, 0.4);
  }
}

// ---------- 基本信息列表 ----------
.profile-info {
  margin: 0;
  padding: 0;
  list-style: none;

  &__row {
    display: flex;
    gap: 16px;
    align-items: center;
    padding: 13px 2px;
    border-bottom: 1px dashed $line-soft;

    &:last-child {
      border-bottom: none;
    }
  }

  &__label {
    flex-shrink: 0;
    width: 72px;
    font-size: 13px;
    color: $muted;
  }

  &__value {
    font-size: 14px;
    color: $ink;
  }
}

// ---------- 修改密码表单 ----------
.profile-form {
  max-width: 420px;

  :deep(.el-form-item__label) {
    color: $ink-2;
  }

  :deep(.el-input__wrapper) {
    border-radius: $radius;
    box-shadow: 0 0 0 1px $line inset;

    &:hover {
      box-shadow: 0 0 0 1px rgba(166, 136, 74, 0.5) inset;
    }

    &.is-focus {
      box-shadow: 0 0 0 1px $gold-deep inset;
    }
  }

  &__cancel {
    border-color: $line;
    background: $paper-2;
    color: $ink-2;

    &:hover {
      border-color: rgba(166, 136, 74, 0.55);
      background: $gold-soft;
      color: $gold-deep;
    }
  }

  &__tip {
    margin-left: 12px;
    font-size: 12px;
    color: $muted;
  }
}
</style>

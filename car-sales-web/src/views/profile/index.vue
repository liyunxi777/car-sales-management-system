<template>
  <div class="profile-page">
    <el-card class="profile-card" shadow="never">
      <template #header>
        <div class="profile-card__header">
          <span>修改密码</span>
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
        label-width="110px"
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
          <el-button v-if="!isForced" @click="onCancel">取消</el-button>
          <span class="profile-form__tip">修改成功后需使用新密码重新登录</span>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { PASSWORD_MIN_LENGTH } from '@/utils/validate'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 首次登录或被重置密码时，路由守卫会带 forcePwd=1 跳到这里 */
const isForced = computed(() => route.query.forcePwd === '1')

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
.profile-page {
  display: flex;
  justify-content: center;
  padding: 24px;
}

.profile-card {
  width: 100%;
  max-width: 560px;

  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    font-weight: 600;
  }

  &__alert {
    margin-bottom: 20px;
  }
}

.profile-form {
  max-width: 420px;

  &__tip {
    margin-left: 12px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}
</style>

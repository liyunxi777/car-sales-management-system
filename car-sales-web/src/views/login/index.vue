<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-card__header">
        <div class="login-card__mark"><span></span></div>
        <h1 class="login-card__title">{{ appTitle }}</h1>
        <p class="login-card__subtitle">AUTO SALES · 整车销售全流程管理</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        size="large"
        class="login-card__form"
        @keyup.enter="handleLogin"
      >
        <el-form-item prop="account">
          <el-input v-model="form.account" placeholder="请输入账号" :prefix-icon="User" clearable />
        </el-form-item>

        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            :prefix-icon="Lock"
            show-password
            clearable
          />
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            class="login-card__submit"
            :loading="loading"
            @click="handleLogin"
          >
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>
        </el-form-item>
      </el-form>

      <div class="login-card__footer">
        <span class="login-card__hint">忘记密码请联系系统管理员重置</span>
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 登录页（需求 FR-1.1 ~ FR-1.4）。
 *
 * - 账号 + 密码登录，密码不落地明文（后端 BCrypt）；
 * - 登录失败提示「账号或密码错误」，连续失败锁定由后端返回业务码承载；
 * - 登录成功后建立 WebSocket 连接并跳转 redirect 或首页；
 * - 首次登录/密码被重置（mustChangePwd）由路由守卫强制跳个人中心改密。
 */
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { useDictStore } from '@/store/dict'
import { messageSocket } from '@/websocket'
import { DICT_CODE } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const dictStore = useDictStore()

const appTitle = import.meta.env.VITE_APP_TITLE || '汽车销售管理系统'
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  account: '',
  password: ''
})

const formRules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const data = await userStore.login({ account: form.account, password: form.password })
    // 登录成功：预热常用字典，避免进入页面后下拉框空白
    dictStore.loadBatch([DICT_CODE.ROLE, DICT_CODE.ORDER_STATUS, DICT_CODE.INTENT_LEVEL])
    // 建立站内消息连接（FR-11.1：登录后自动建连，握手携带 token）
    messageSocket.connect()

    // 首次登录/密码被重置：直接引导改密，不进入业务页
    if (data?.employee?.mustChangePwd || data?.mustChangePwd) {
      ElMessage.warning('首次登录或密码已被重置，请先修改密码')
      router.push({ path: '/profile', query: { forcePwd: '1' } })
      return
    }

    ElMessage.success('登录成功')
    // 优先回到登录前尝试访问的页面
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    router.push(redirect || '/dashboard')
  } catch {
    // 具体文案（账号密码错误 / 账号停用 / 锁定）已由 axios 拦截器按后端 msg 弹出
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  overflow: hidden;
  background:
    radial-gradient(1200px 600px at 85% -10%, rgba(201, 169, 106, 0.08), transparent 60%),
    linear-gradient(150deg, #181d23 0%, #14181d 55%, #0f1216 100%);
}

.login-card {
  width: 400px;
  padding: 40px 36px 28px;
  background-color: #fff;
  border: 1px solid #e7e3d9;
  border-radius: 8px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.35);

  &__header {
    margin-bottom: 28px;
    text-align: center;
  }

  &__mark {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 44px;
    height: 44px;
    margin: 0 auto 18px;
    border: 1px solid rgba(201, 169, 106, 0.65);
    border-radius: 3px;
    background: linear-gradient(135deg, rgba(201, 169, 106, 0.14), rgba(201, 169, 106, 0));
    transform: rotate(45deg);

    span {
      width: 12px;
      height: 12px;
      background: #c9a96a;
      border-radius: 2px;
      box-shadow: 0 0 12px rgba(201, 169, 106, 0.5);
      transform: rotate(-45deg);
    }
  }

  &__title {
    margin: 0;
    font-size: 22px;
    font-weight: 600;
    color: #1f242a;
    letter-spacing: 3px;
  }

  &__subtitle {
    margin: 10px 0 0;
    font-size: 12px;
    color: #8a9098;
    letter-spacing: 0.5px;
  }

  &__form {
    :deep(.el-input__wrapper) {
      padding: 4px 12px;
    }
  }

  &__submit {
    width: 100%;
    letter-spacing: 4px;
  }

  &__footer {
    padding-top: 4px;
    text-align: center;
  }

  &__hint {
    font-size: 12px;
    color: #b0b4ae;
  }
}
</style>

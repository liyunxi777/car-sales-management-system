<template>
  <div class="app-layout">
    <aside class="app-layout__sidebar" :class="{ 'app-layout__sidebar--collapsed': collapsed }">
      <div class="app-logo">
        <div class="app-logo__mark"><span></span></div>
        <div v-show="!collapsed" class="app-logo__brand">
          <div class="app-logo__name">{{ appTitle }}</div>
          <div class="app-logo__sub">AUTO SALES</div>
        </div>
      </div>
      <sidebar-menu :collapsed="collapsed" />
    </aside>

    <div class="app-layout__main">
      <header class="app-header">
        <div class="app-header__left">
          <el-icon class="app-header__collapse" @click="toggleCollapse">
            <Expand v-if="collapsed" />
            <Fold v-else />
          </el-icon>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item v-for="(item, index) in breadcrumbs" :key="index">
              {{ item }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="app-header__right">
          <!-- 连接状态：便于开发期确认 WebSocket 是否建连成功 -->
          <el-tooltip :content="wsTip" placement="bottom">
            <span class="app-header__ws" :class="`app-header__ws--${wsState}`">
              <el-icon><Link /></el-icon>
            </span>
          </el-tooltip>

          <message-bell />

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="app-header__user">
              <el-avatar :size="28" class="app-header__avatar">
                {{ avatarText }}
              </el-avatar>
              <span class="app-header__name">{{ userStore.userName || '未登录' }}</span>
              <el-tag size="small" type="info">{{ roleLabel }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><UserFilled /></el-icon>个人中心
                </el-dropdown-item>
                <el-dropdown-item command="password">
                  <el-icon><Lock /></el-icon>修改密码
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="app-content">
        <router-view v-slot="{ Component }">
          <keep-alive :max="10">
            <component :is="Component" :key="route.path" />
          </keep-alive>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
/**
 * 主布局（需求 8：左侧菜单 + 顶部用户信息区 + 主内容区）。
 *
 * 职责：
 * - 菜单折叠状态；
 * - 顶栏面包屑、WebSocket 连接指示、消息铃铛、用户下拉；
 * - 挂载后建立站内消息连接并订阅推送（FR-11.1 / CLAUDE.md 2.7.1）；
 * - 页面内禁止直接 `new WebSocket()`，统一走 `@/websocket` 封装。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import SidebarMenu from './components/SidebarMenu.vue'
import MessageBell from './components/MessageBell.vue'
import { useUserStore } from '@/store/user'
import { useMessageStore } from '@/store/message'
import { useLogout } from '@/composables/useLogout'
import { messageSocket, WS_STATE } from '@/websocket'
import { ROLE_NAME } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const messageStore = useMessageStore()
const { logout } = useLogout()

const appTitle = import.meta.env.VITE_APP_TITLE || '汽车销售管理系统'
const collapsed = ref(false)
const wsState = ref(WS_STATE.CLOSED)

/** 头像文字：取姓名末字，无姓名时取账号首字符 */
const avatarText = computed(() => {
  const name = userStore.userName
  if (!name) return 'U'
  return name.length > 2 ? name.slice(-2) : name
})

const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '-')

/** 面包屑：取路由链上声明了 title 的记录 */
const breadcrumbs = computed(() => {
  const titles = (route.matched || [])
    .map(record => record.meta?.title)
    .filter(title => Boolean(title))
  // 首页作为固定起点，避免面包屑只有一级
  return titles.length > 0 && titles[0] !== '首页' ? ['首页', ...titles] : ['首页']
})

const wsTip = computed(() => {
  const map = {
    [WS_STATE.OPEN]: '消息连接正常',
    [WS_STATE.CONNECTING]: '消息连接中…',
    [WS_STATE.CLOSED]: '消息连接已断开，正在自动重连'
  }
  return map[wsState.value] || '消息连接状态未知'
})

function toggleCollapse() {
  collapsed.value = !collapsed.value
}

/** 用户下拉命令处理 */
function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
    return
  }
  if (command === 'password') {
    router.push({ path: '/profile', query: { tab: 'password' } })
    return
  }
  if (command === 'logout') {
    // 危险操作二次确认（CLAUDE.md 2.7）
    ElMessageBox.confirm('确认退出登录？', '提示', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
      .then(() => logout())
      .catch(() => {
        // 用户取消，无需处理
      })
  }
}

let offMessage = null
let offState = null

onMounted(() => {
  // 订阅推送：去重与未读数更新在 message store 中处理
  offMessage = messageSocket.onMessage(message => {
    messageStore.handleIncoming(message)
  })
  offState = messageSocket.onStateChange(state => {
    wsState.value = state
  })

  // 进入主布局即建连（路由守卫已确保登录态），并拉取一次未读数做离线补偿
  messageSocket.connect()
  messageStore.fetchUnreadCount()
  wsState.value = messageSocket.state
})

onBeforeUnmount(() => {
  offMessage?.()
  offState?.()
  // 布局卸载不关闭连接：SPA 内部跳转不应断开消息通道，
  // 关闭时机由退出登录 / 401 事件决定
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.app-layout {
  display: flex;
  height: 100vh;
  overflow: hidden;

  &__sidebar {
    display: flex;
    flex-direction: column;
    flex-shrink: 0;
    width: $sidebar-width;
    overflow: hidden;
    background: linear-gradient(180deg, #181d23 0%, #14181d 100%);
    border-right: 1px solid rgba(255, 255, 255, 0.04);
    transition: width 0.25s;

    &--collapsed {
      width: $sidebar-collapsed-width;
    }
  }

  &__main {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    overflow: hidden;
  }
}

.app-logo {
  display: flex;
  flex-shrink: 0;
  gap: 12px;
  align-items: center;
  height: 76px;
  padding: 0 22px;
  overflow: hidden;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);

  &__mark {
    display: flex;
    flex: none;
    align-items: center;
    justify-content: center;
    width: 30px;
    height: 30px;
    border: 1px solid rgba(201, 169, 106, 0.65);
    border-radius: 2px;
    background: linear-gradient(135deg, rgba(201, 169, 106, 0.14), rgba(201, 169, 106, 0));
    transform: rotate(45deg);

    span {
      width: 9px;
      height: 9px;
      background: #c9a96a;
      border-radius: 1px;
      box-shadow: 0 0 12px rgba(201, 169, 106, 0.5);
      transform: rotate(-45deg);
    }
  }

  &__brand {
    overflow: hidden;
    white-space: nowrap;
  }

  &__name {
    font-size: 15px;
    font-weight: 600;
    line-height: 1.2;
    color: #f3f1ea;
    letter-spacing: 3px;
    white-space: nowrap;
  }

  &__sub {
    margin-top: 4px;
    font-size: 8px;
    color: #8f8b7f;
    letter-spacing: 1.6px;
  }
}

.app-header {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  height: $header-height;
  padding: 0 24px;
  background: rgba(255, 255, 255, 0.94);
  border-bottom: 1px solid #e7e3d9;
  backdrop-filter: blur(6px);

  &__left,
  &__right {
    display: flex;
    gap: 16px;
    align-items: center;
  }

  &__collapse {
    font-size: 18px;
    color: #646b73;
    cursor: pointer;

    &:hover {
      color: $color-primary;
    }
  }

  &__ws {
    display: flex;
    align-items: center;
    font-size: 16px;

    &--OPEN {
      color: $color-success;
    }

    &--CONNECTING {
      color: $color-warning;
    }

    &--CLOSED {
      color: $color-info;
    }
  }

  &__user {
    display: flex;
    gap: 8px;
    align-items: center;
    padding: 4px 8px;
    cursor: pointer;
    border-radius: 4px;

    &:hover {
      background-color: #f6f5f1;
    }
  }

  &__avatar {
    color: #e8d9b7;
    background: linear-gradient(145deg, #2c3239, #1c2228);
    border: 1px solid rgba(201, 169, 106, 0.35);
  }

  &__name {
    font-size: 14px;
    color: #1f242a;
  }
}

.app-content {
  flex: 1;
  overflow: auto;
  background-color: $page-bg;
}
</style>

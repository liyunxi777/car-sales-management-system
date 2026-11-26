import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { constantRoutes, layoutRoutes, notFoundRoute } from './routes'
import { useUserStore } from '@/store/user'
import { getToken } from '@/utils/auth'
import { hasRole } from '@/utils/permission'
import { messageSocket } from '@/websocket'

/**
 * 路由与权限守卫（需求 3.3 / CLAUDE.md 2.7）。
 *
 * 守卫职责：
 * 1. 未登录访问受保护页面 → 跳登录页并记录 redirect；
 * 2. 已登录但 store 为空（刷新页面）→ 拉取当前用户信息恢复登录态；
 * 3. 角色不符 → 跳 403（矩阵越权拦截，前端隐藏 + 后端拦截双重保障）；
 * 4. 首次登录/密码被重置（must_change_pwd）→ 强制跳个人中心改密（FR-1.5）；
 * 5. 登录态可用后确保 WebSocket 已连接（FR-11.1），退出时由 useLogout 关闭。
 */

const router = createRouter({
  history: createWebHistory(),
  routes: [...constantRoutes, ...layoutRoutes, notFoundRoute],
  scrollBehavior: () => ({ top: 0 })
})

/** 无需登录即可访问的路径 */
const WHITE_LIST = ['/login', '/403', '/404']

/** 强制改密时允许访问的路径（避免守卫把用户锁死在个人中心） */
const PWD_CHANGE_ALLOWED = ['/profile', '/login']

router.beforeEach(async (to, from, next) => {
  const userStore = useUserStore()
  const token = getToken()

  // 未登录
  if (!token) {
    if (WHITE_LIST.includes(to.path)) {
      next()
      return
    }
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  // 已登录仍访问登录页 → 回首页
  if (to.path === '/login') {
    next({ path: '/dashboard' })
    return
  }

  // 刷新页面后 store 为空，用 token 拉取用户信息恢复登录态
  if (!userStore.role) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      // 拉取失败（token 失效/后端异常）：清登录态回登录页
      userStore.clearLoginState()
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }
  }

  // 登录态可用后确保消息通道已连接（多标签页各自建连，FR-11.2）
  messageSocket.connect()

  // 首次登录/密码被重置：强制修改密码（FR-1.3 / ResultCode 1009）
  if (userStore.userInfo.mustChangePwd && !PWD_CHANGE_ALLOWED.includes(to.path)) {
    ElMessage.warning('首次登录或密码已被重置，请先修改密码')
    next({ path: '/profile', query: { forcePwd: '1' } })
    return
  }

  // 角色校验：meta.roles 为空表示所有登录角色可访问
  const roles = collectRoles(to)
  if (!hasRole(userStore.role, roles)) {
    next({ path: '/403' })
    return
  }

  next()
})

router.afterEach(to => {
  const title = to.meta?.title
  const appTitle = import.meta.env.VITE_APP_TITLE || '汽车销售管理系统'
  document.title = title ? `${title} - ${appTitle}` : appTitle
})

/**
 * 收集当前路由及其父级声明的角色限制。
 * 子路由未声明 roles 时继承父级，避免子页面绕过父级权限。
 * @param {object} to RouteNormalized
 * @returns {string[]} 允许的角色，空数组表示不限制
 */
function collectRoles(to) {
  const roles = []
  const matched = to.matched || []
  for (const record of matched) {
    const declared = record.meta?.roles
    if (Array.isArray(declared) && declared.length > 0) {
      roles.push(...declared)
    }
  }
  // 父级有限制而子级未声明时，取父级限制的交集语义：只要命中任一父级限制即可
  return [...new Set(roles)]
}

export default router

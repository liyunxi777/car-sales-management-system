import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi, logout as logoutApi, getCurrentUser, changePassword } from '@/api/auth'
import { getToken, setToken, getUser, setUser, clearAuth } from '@/utils/auth'
import { ROLE } from '@/utils/constants'

/**
 * 用户与登录态 store。
 *
 * 职责（CLAUDE.md 1.3 / 2.6）：保存 token 与用户信息、提供角色判定、
 * 统一登录/退出入口（退出时同时关闭 WebSocket，见 layouts 中的监听）。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(getToken())
  const userInfo = ref(getUser() || {})

  /** 当前角色编码 */
  const role = computed(() => userInfo.value.role || '')

  /** 当前用户显示名 */
  const userName = computed(() => userInfo.value.name || userInfo.value.account || '')

  /** 员工ID（字符串，避免 JS 精度丢失） */
  const userId = computed(() => (userInfo.value.id != null ? String(userInfo.value.id) : ''))

  const isLoggedIn = computed(() => Boolean(token.value))

  /** 角色判定快捷方法，菜单与按钮权限共用 */
  const isAdmin = computed(() => role.value === ROLE.ADMIN)
  const isSales = computed(() => role.value === ROLE.SALES)
  const isStock = computed(() => role.value === ROLE.STOCK)
  const isFinance = computed(() => role.value === ROLE.FINANCE)

  /**
   * 判断当前角色是否在允许列表内。
   * @param {string[]} roles 允许的角色，空数组表示不限制
   */
  function hasRole(roles) {
    if (!roles || roles.length === 0) return true
    return roles.includes(role.value)
  }

  /** 登录：保存 token 与用户信息 */
  async function login(form) {
    const res = await loginApi(form)
    const data = res.data || {}
    token.value = data.token || ''
    // 必须把后端下发的有效期一并存入，否则 utils/request.js 的续签节流
    // （shouldRefreshToken）拿不到过期时间戳，FR-1.4 的滑动会话不会生效
    setToken(token.value, data.tokenExpireSeconds)
    // 后端返回的用户信息（id/name/role/account 等）整体缓存，刷新页面时恢复
    const user = data.employee || data.user || data
    userInfo.value = user
    setUser(user)
    return data
  }

  /**
   * 拉取当前登录人信息。
   * 页面刷新后 token 仍在 localStorage，但 store 已重置，路由守卫据此恢复。
   */
  async function fetchUserInfo() {
    const res = await getCurrentUser()
    userInfo.value = res.data || {}
    setUser(userInfo.value)
    return userInfo.value
  }

  /**
   * 清除本地登录态（不调用后端），供 401 拦截与强制下线使用。
   * 会派发 logout 事件让 WebSocket 客户端关闭连接。
   */
  function clearLoginState() {
    token.value = ''
    userInfo.value = {}
    clearAuth()
    window.dispatchEvent(new CustomEvent('car-sales:logout'))
  }

  /** 退出登录：先通知后端，无论成败都清本地态 */
  async function logout() {
    try {
      await logoutApi()
    } finally {
      clearLoginState()
    }
  }

  /** 修改本人密码（FR-1.5），成功后须重新登录 */
  async function updatePassword(form) {
    const res = await changePassword(form)
    return res.data
  }

  return {
    token,
    userInfo,
    role,
    userName,
    userId,
    isLoggedIn,
    isAdmin,
    isSales,
    isStock,
    isFinance,
    hasRole,
    login,
    fetchUserInfo,
    clearLoginState,
    logout,
    updatePassword
  }
})

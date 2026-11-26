/**
 * 登录态本地存储。
 *
 * token 存 localStorage（CLAUDE.md 2.6）；键名集中管理，禁止散落字符串。
 */

const TOKEN_KEY = 'car-sales-token'
const USER_KEY = 'car-sales-user'

/** 读取 token */
export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

/** 写入 token */
export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token || '')
}

/**
 * 读取登录用户信息。
 * 解析失败返回 null，由调用方按未登录处理，避免脏数据导致白屏。
 */
export function getUser() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    localStorage.removeItem(USER_KEY)
    return null
  }
}

/** 写入登录用户信息（id/name/role 等） */
export function setUser(user) {
  if (!user) {
    localStorage.removeItem(USER_KEY)
    return
  }
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

/** 清除全部登录态 */
export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

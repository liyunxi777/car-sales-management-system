/**
 * 登录态本地存储。
 *
 * token 存 localStorage（CLAUDE.md 2.6）；键名集中管理，禁止散落字符串。
 */

const TOKEN_KEY = 'car-sales-token'
const USER_KEY = 'car-sales-user'
const TOKEN_EXPIRE_AT_KEY = 'car-sales-token-expire-at'
const TOKEN_LIFETIME_KEY = 'car-sales-token-lifetime'

/** 读取 token */
export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

/**
 * 写入 token 及其有效期信息。
 * @param {string} token
 * @param {number} [expireSeconds] 后端下发的有效期（秒），用于前端安排续签节流
 */
export function setToken(token, expireSeconds) {
  localStorage.setItem(TOKEN_KEY, token || '')
  if (token && expireSeconds) {
    const lifetimeMs = Number(expireSeconds) * 1000
    localStorage.setItem(TOKEN_LIFETIME_KEY, String(lifetimeMs))
    localStorage.setItem(TOKEN_EXPIRE_AT_KEY, String(Date.now() + lifetimeMs))
  } else {
    localStorage.removeItem(TOKEN_LIFETIME_KEY)
    localStorage.removeItem(TOKEN_EXPIRE_AT_KEY)
  }
}

/**
 * 是否已到续签时机：剩余有效期不足总有效期的一半。
 *
 * 用于实现 FR-1.4「30 分钟无操作退出」——有操作就滑动续期，无操作则 token 自然过期。
 * 以「剩余不足一半」为阈值而非每次请求都续签，避免请求量放大一倍打到 /refresh。
 *
 * @returns {boolean} 缺少有效期记录（如旧版本登录态）时返回 false，
 *   此时不主动续签，过期后由拦截器按 401 正常处理
 */
export function shouldRefreshToken() {
  if (!getToken()) return false
  const expireAt = Number(localStorage.getItem(TOKEN_EXPIRE_AT_KEY))
  const lifetime = Number(localStorage.getItem(TOKEN_LIFETIME_KEY))
  if (!expireAt || !lifetime) return false

  const remaining = expireAt - Date.now()
  // 已过期不续签：交给拦截器判 401，避免用过期 token 打无意义的请求
  if (remaining <= 0) return false
  return remaining < lifetime / 2
}

/** 读取登录用户信息 */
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
  localStorage.removeItem(TOKEN_EXPIRE_AT_KEY)
  localStorage.removeItem(TOKEN_LIFETIME_KEY)
}

import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getToken, setToken, clearAuth, shouldRefreshToken } from '@/utils/auth'
import { CODE_SUCCESS, CODE_UNAUTHORIZED } from '@/utils/constants'

/**
 * Axios 统一封装（CLAUDE.md 2.7）。
 *
 * 响应处理约定：
 * - HTTP 401 → 清除登录态 + 关闭 WebSocket + 跳登录页；
 * - HTTP 403 → 提示「无权限」；
 * - HTTP 400 → 优先显示响应体 msg（校验错误），否则提示「参数错误」；
 * - HTTP 404 → 提示「资源不存在」；
 * - HTTP 2xx 但 code != 0 → 弹 ElMessage.error(msg)；
 * - 其余 HTTP 错误 → 提示「系统繁忙」，不向前端暴露堆栈。
 *
 * 业务码 1001/1002/1003 虽由 HTTP 200 承载（CLAUDE.md 2.3），同样按未登录处理。
 */

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json;charset=UTF-8' }
})

/** 401 只弹一次提示，避免并发请求刷屏 */
let unauthorizedNotified = false

/**
 * 进行中的续签 Promise（single-flight）。
 *
 * 页面初始化常并发十几个请求，若每个都各自续签，会同时打出十几个 /refresh。
 * 这里让首个请求真正发起续签，其余请求复用同一个 Promise，只打一次。
 */
let refreshing = null

/**
 * 续签 token，保证并发下只请求一次。
 *
 * 用裸 axios 而非 `service`：一是避免 `/refresh` 再走请求拦截器造成无限递归，
 * 二是避免 `api/auth.js` → `utils/request.js` → `api/auth.js` 的循环依赖。
 *
 * 续签失败时**不**清除登录态：token 可能仍有效（如网络抖动、后端临时不可用），
 * 让它自然过期再由响应拦截器按 401 处理，避免把用户提前踢下线。
 */
function ensureTokenRefreshed() {
  if (refreshing) return refreshing

  refreshing = axios
    .post(`${import.meta.env.VITE_API_BASE_URL || '/api'}/auth/refresh`, null, {
      headers: { Authorization: `Bearer ${getToken()}` },
      timeout: 10000
    })
    .then(response => {
      const body = response.data
      // 后端契约：Result<TokenVO>，data 为 { token, tokenExpireSeconds }
      if (body && body.code === CODE_SUCCESS && body.data?.token) {
        setToken(body.data.token, body.data.tokenExpireSeconds)
      }
    })
    .catch(() => {
      // 续签失败静默忽略，原 token 仍会随请求发出
    })
    .finally(() => {
      refreshing = null
    })

  return refreshing
}

/**
 * 清除登录态并跳登录页。
 * 通过 CustomEvent 通知 WebSocket 客户端关闭连接（CLAUDE.md 2.7.1：
 * HTTP 401 清除登录态时须同时关闭 WebSocket），避免 store 与 socket 互相循环依赖。
 */
function handleUnauthorized(message) {
  clearAuth()
  window.dispatchEvent(new CustomEvent('car-sales:logout'))
  if (!unauthorizedNotified) {
    unauthorizedNotified = true
    ElMessageBox.alert(message || '登录状态已失效，请重新登录', '提示', {
      type: 'warning',
      confirmButtonText: '重新登录'
    })
      .catch(() => {})
      .finally(() => {
        unauthorizedNotified = false
        // 路由为 history 模式（router/index.js: createWebHistory），路径在 pathname + search 中
        const { pathname, search } = window.location
        // 已在登录页时不再跳转，避免 redirect 参数指向登录页自身造成回环
        if (pathname === '/login') return
        window.location.href = `/login?redirect=${encodeURIComponent(pathname + search)}`
      })
  }
}

// 请求拦截：带上 Authorization，并按需续签 token
service.interceptors.request.use(
  async config => {
    // 登录接口本身不需要 token，也不触发续签
    if (config.url === '/auth/login') {
      return config
    }

    // 滑动会话（FR-1.4）：剩余有效期不足一半时续签，保证「有操作就不掉线」
    if (shouldRefreshToken()) {
      await ensureTokenRefreshed()
    }

    // 续签可能失败，这里重新读取，确保带上最新 token
    const token = getToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截：HTTP 状态码 + 业务码双层处理
service.interceptors.response.use(
  response => {
    const res = response.data

    // 二进制流（导出文件下载）直接透传，不做业务码判断
    if (response.config.responseType === 'blob') {
      return response
    }

    // 后端未返回统一 Result 结构时原样返回，交由调用方判断
    if (res === null || typeof res !== 'object' || !('code' in res)) {
      return res
    }

    if (res.code === CODE_SUCCESS) {
      return res
    }

    // 业务码形式的未登录（HTTP 200 + code 1001/1002/1003）
    if (CODE_UNAUTHORIZED.includes(res.code)) {
      handleUnauthorized(res.msg)
      return Promise.reject(res)
    }

    // 其余业务错误：HTTP 200 + code != 0，弹 msg 并 reject
    const msg = res.msg || '操作失败'
    if (!response.config.silent) {
      ElMessage.error(msg)
    }
    return Promise.reject(Object.assign(new Error(msg), { code: res.code, data: res.data }))
  },
  error => {
    const { response, config = {} } = error

    if (response) {
      const { status, data } = response
      // 后端全局异常处理器返回的 Result 体，优先取其中的 msg
      const bodyMsg = data && typeof data === 'object' ? data.msg : ''

      let msg
      switch (status) {
        case 400:
          msg = bodyMsg || '参数错误'
          break
        case 401:
          handleUnauthorized(bodyMsg)
          return Promise.reject(error)
        case 403:
          msg = bodyMsg || '无权限执行该操作'
          break
        case 404:
          msg = bodyMsg || '资源不存在'
          break
        default:
          msg = bodyMsg || '系统繁忙，请稍后重试'
      }

      if (!config.silent) {
        ElMessage.error(msg)
      }
      return Promise.reject(Object.assign(error, { message: msg }))
    }

    // 网络层错误（超时、断网），不暴露技术细节给用户
    const isTimeout = error.code === 'ECONNABORTED' || /timeout/i.test(error.message || '')
    const msg = isTimeout ? '请求超时，请检查网络后重试' : '网络异常，请检查后端服务是否启动'
    if (!config.silent) {
      ElMessage.error(msg)
    }
    return Promise.reject(Object.assign(error, { message: msg }))
  }
)

export default service

/**
 * 常用请求方法封装。
 * 支持 `config.silent = true` 关闭默认错误弹窗（由调用方自行处理）。
 */
export const http = {
  get(url, params, config = {}) {
    return service.get(url, { params, ...config })
  },
  post(url, data, config = {}) {
    return service.post(url, data, config)
  },
  put(url, data, config = {}) {
    return service.put(url, data, config)
  },
  patch(url, data, config = {}) {
    return service.patch(url, data, config)
  },
  delete(url, config = {}) {
    return service.delete(url, config)
  },
  /** 文件上传（multipart/form-data） */
  upload(url, formData, config = {}) {
    return service.post(url, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      ...config
    })
  },
  /** 二进制下载（导出报表文件） */
  download(url, config = {}) {
    return service.get(url, { responseType: 'blob', ...config })
  }
}

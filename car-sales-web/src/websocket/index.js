import { getToken } from '@/utils/auth'
import { WS_HEARTBEAT_PAYLOAD } from '@/utils/constants'

/**
 * WebSocket 客户端封装（CLAUDE.md 2.7.1）。
 *
 * 约定：
 * - 端点固定 `/ws/messages`，页面内禁止直接 `new WebSocket()`，统一走本模块；
 * - 握手携带 JWT（URL 查询参数 token），与 HTTP 拦截器同一套校验逻辑；
 * - 心跳：按固定间隔发送心跳帧，服务端超时未响应会清理连接，客户端据此重连；
 * - 断线重连：指数退避 1s/2s/4s…上限 30s（FR-11.8）；
 * - 消息去重在 message store 中按 messageId 处理；
 * - HTTP 401 清除登录态时须同时关闭连接：本模块监听 `car-sales:logout` 事件。
 */

/** 连接状态枚举 */
export const WS_STATE = {
  CLOSED: 'CLOSED',
  CONNECTING: 'CONNECTING',
  OPEN: 'OPEN'
}

/** 默认配置 */
const DEFAULT_OPTIONS = {
  /** 重连退避基数（毫秒） */
  retryBaseDelay: 1000,
  /** 重连最大间隔（毫秒），对应 CLAUDE.md「上限 30s」 */
  retryMaxDelay: 30000,
  /** 最大重连次数，超出后停止自动重连（可由用户手动触发） */
  maxRetryCount: 20
}

class MessageSocket {
  constructor() {
    this.options = { ...DEFAULT_OPTIONS }
    this.ws = null
    this.state = WS_STATE.CLOSED
    this.retryCount = 0
    this.heartbeatTimer = null
    this.retryTimer = null
    /** 是否由代码主动关闭（主动关闭不触发重连） */
    this.manualClosed = false
    /** 消息回调集合 */
    this.listeners = new Set()
    /** 状态回调集合 */
    this.stateListeners = new Set()
    /** 心跳间隔（毫秒），从环境变量读取 */
    this.heartbeatInterval = Number(import.meta.env.VITE_WS_HEARTBEAT_INTERVAL) || 30000
  }

  /**
   * 注册消息监听器。
   * @param {(message: object) => void} handler
   * @returns {() => void} 取消注册函数
   */
  onMessage(handler) {
    if (typeof handler !== 'function') return () => {}
    this.listeners.add(handler)
    return () => this.listeners.delete(handler)
  }

  /** 注册连接状态监听器 */
  onStateChange(handler) {
    if (typeof handler !== 'function') return () => {}
    this.stateListeners.add(handler)
    return () => this.stateListeners.delete(handler)
  }

  /** 构造带 token 的连接地址 */
  buildUrl() {
    const path = import.meta.env.VITE_WS_URL || '/ws/messages'
    const token = getToken()
    // 开发环境走 Vite 代理（同源相对路径）；生产环境由 Nginx 转发 Upgrade
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    const base = `${protocol}//${window.location.host}${path}`
    return token ? `${base}?token=${encodeURIComponent(token)}` : base
  }

  /** 切换状态并通知监听器 */
  setState(state) {
    if (this.state === state) return
    this.state = state
    this.stateListeners.forEach(handler => {
      try {
        handler(state)
      } catch (error) {
        console.warn('[ws] 状态回调异常', error)
      }
    })
  }

  /**
   * 建立连接。
   * 未登录时不连接（FR-11.1：未登录或令牌失效的连接不予建立）。
   */
  connect() {
    if (!getToken()) {
      console.info('[ws] 未登录，跳过连接')
      return
    }
    // 已有连接或正在连接时不重复建连（多标签页各自持有自己的连接）
    if (this.ws && (this.state === WS_STATE.OPEN || this.state === WS_STATE.CONNECTING)) {
      return
    }

    this.manualClosed = false
    this.clearTimers()
    this.setState(WS_STATE.CONNECTING)

    try {
      this.ws = new WebSocket(this.buildUrl())
    } catch (error) {
      console.error('[ws] 创建连接失败', error)
      this.scheduleReconnect()
      return
    }

    this.ws.onopen = () => {
      this.retryCount = 0
      this.setState(WS_STATE.OPEN)
      this.startHeartbeat()
    }

    this.ws.onmessage = event => this.handleRawMessage(event)

    this.ws.onerror = event => {
      // 具体错误细节浏览器不暴露，仅记录并重连
      console.warn('[ws] 连接错误', event)
    }

    this.ws.onclose = event => {
      this.stopHeartbeat()
      this.setState(WS_STATE.CLOSED)
      if (this.manualClosed) return
      console.info('[ws] 连接关闭，准备重连', event.code)
      this.scheduleReconnect()
    }
  }

  /**
   * 处理服务端帧：心跳响应丢弃，业务消息解析后分发。
   * @param {MessageEvent} event
   */
  handleRawMessage(event) {
    const raw = event?.data
    if (typeof raw !== 'string' || raw === '') return

    // 服务端心跳回包（pong），收到即视为连接存活，重置心跳计时
    if (raw === 'pong' || raw === WS_HEARTBEAT_PAYLOAD) {
      this.startHeartbeat()
      return
    }

    let message
    try {
      message = JSON.parse(raw)
    } catch (error) {
      console.warn('[ws] 消息解析失败，已忽略', error)
      return
    }

    this.listeners.forEach(handler => {
      try {
        handler(message)
      } catch (error) {
        // 单个监听器异常不得影响其他监听器
        console.error('[ws] 消息处理异常', error)
      }
    })
  }

  /** 启动心跳：先清理旧计时器，避免重复发送 */
  startHeartbeat() {
    this.stopHeartbeat()
    this.heartbeatTimer = setInterval(() => {
      if (this.ws && this.ws.readyState === WebSocket.OPEN) {
        try {
          this.ws.send(WS_HEARTBEAT_PAYLOAD)
        } catch (error) {
          console.warn('[ws] 心跳发送失败', error)
        }
      }
    }, this.heartbeatInterval)
  }

  stopHeartbeat() {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  /** 指数退避重连：1s → 2s → 4s … 上限 30s（FR-11.8） */
  scheduleReconnect() {
    if (this.manualClosed) return
    if (this.retryCount >= this.options.maxRetryCount) {
      console.warn('[ws] 重连次数已达上限，停止自动重连')
      return
    }
    // 未登录时不再重连，避免登录页持续无效重试
    if (!getToken()) return

    const delay = Math.min(
      this.options.retryBaseDelay * Math.pow(2, this.retryCount),
      this.options.retryMaxDelay
    )
    this.retryCount += 1
    this.retryTimer = setTimeout(() => {
      this.retryTimer = null
      this.connect()
    }, delay)
  }

  clearTimers() {
    this.stopHeartbeat()
    if (this.retryTimer) {
      clearTimeout(this.retryTimer)
      this.retryTimer = null
    }
  }

  /**
   * 主动关闭连接（退出登录、401 强制下线时调用）。
   * 主动关闭不触发重连，并重置重连计数。
   */
  close() {
    this.manualClosed = true
    this.clearTimers()
    this.retryCount = 0
    if (this.ws) {
      // 先摘掉回调，避免 close 事件触发重连逻辑
      this.ws.onclose = null
      this.ws.onerror = null
      this.ws.onmessage = null
      this.ws.onopen = null
      try {
        this.ws.close()
      } catch {
        // 关闭异常无需处理，连接终会释放
      }
      this.ws = null
    }
    this.setState(WS_STATE.CLOSED)
  }

  /** 当前是否已连接 */
  isOpen() {
    return this.state === WS_STATE.OPEN && this.ws?.readyState === WebSocket.OPEN
  }

  /** 是否可见性恢复后需要重连（页面从后台切回时调用） */
  reconnectIfNeeded() {
    if (this.manualClosed) return
    if (!getToken()) return
    if (this.isOpen() || this.state === WS_STATE.CONNECTING) return
    this.retryCount = 0
    this.connect()
  }
}

/** 单例：整个应用共用一条消息连接 */
export const messageSocket = new MessageSocket()

/**
 * 初始化 WebSocket 客户端。
 *
 * 在应用启动时调用一次：注册 401/退出登录事件与页面可见性监听。
 * 页面内禁止自行 `new WebSocket()`（CLAUDE.md 2.7.1）。
 */
export function setupMessageSocket() {
  // HTTP 401 或主动退出时清除登录态，须同时关闭 WebSocket 连接
  window.addEventListener('car-sales:logout', () => {
    messageSocket.close()
  })

  // 标签页从后台切回时补一次连接检查，弥补浏览器节流导致的断连
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') {
      messageSocket.reconnectIfNeeded()
    }
  })

  return messageSocket
}

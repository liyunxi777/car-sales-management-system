import { defineStore } from 'pinia'
import { ref } from 'vue'
import { ElNotification } from 'element-plus'
import { pageMessages, getUnreadCount, markMessageRead, markAllMessagesRead } from '@/api/message'
import { EVENT_ICON, EVENT_TAG_TYPE, BIZ_ROUTE } from '@/utils/constants'

/**
 * 消息 store（需求 5.11 / CLAUDE.md 2.7.1）。
 *
 * 职责：
 * - 维护未读数（顶部铃铛角标）与消息列表；
 * - 接收 WebSocket 推送的新消息：按 messageId 去重后更新未读数与列表；
 * - 提供标记已读、跳转业务详情（按权限矩阵由路由守卫二次校验）。
 *
 * 历史消息一律走 REST 拉取，WebSocket 只做实时触达（FR-11.6 离线补偿）。
 */
export const useMessageStore = defineStore('message', () => {
  /** 未读消息数 */
  const unreadCount = ref(0)
  /** 铃铛面板中的最近消息（不维护完整分页列表） */
  const recentMessages = ref([])
  /** 已见过的 messageId，用于去重（FR-11.3：消息必含消息ID，前端据此去重） */
  const seenIds = new Set()
  const loading = ref(false)

  /** 拉取未读数，失败静默（不打扰主流程） */
  async function fetchUnreadCount() {
    try {
      const res = await getUnreadCount()
      unreadCount.value = Number(res.data ?? 0)
    } catch {
      // 未读数拉取失败不影响页面，保留旧值
    }
  }

  /** 加载最近消息（铃铛面板用） */
  async function fetchRecent(pageSize = 10) {
    loading.value = true
    try {
      const res = await pageMessages({ pageNum: 1, pageSize })
      const records = res.data?.records || []
      recentMessages.value = records
      records.forEach(item => seenIds.add(String(item.messageId)))
      if (res.data?.total != null) {
        // 未读数以后端为准，避免本地累加漂移
        await fetchUnreadCount()
      }
    } catch {
      recentMessages.value = []
    } finally {
      loading.value = false
    }
  }

  /**
   * 处理 WebSocket 推送的新消息。
   *
   * 去重后前插列表并 +1 未读；同时给轻量提示（需求 8：不遮挡当前操作，
   * 用 Notification 而非 MessageBox）。
   * @param {object} message 统一 JSON 消息体，字段见 CLAUDE.md 2.7.1
   */
  function handleIncoming(message) {
    if (!message) return
    const id = String(message.messageId ?? '')
    if (!id || seenIds.has(id)) return

    seenIds.add(id)
    unreadCount.value += 1
    recentMessages.value = [message, ...recentMessages.value].slice(0, 20)

    // 轻量提示：右上角、自动关闭，不阻塞当前操作
    ElNotification({
      title: message.title || '新消息',
      message: message.content || '',
      type: 'info',
      duration: 4000,
      position: 'top-right'
    })
  }

  /**
   * 标记单条已读：成功后本地同步未读数与列表状态。
   * @param {string|number} id messageId
   */
  async function readMessage(id) {
    await markMessageRead(id)
    const key = String(id)
    const target = recentMessages.value.find(item => String(item.messageId) === key)
    if (target && !target.isRead) {
      target.isRead = true
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    }
  }

  /** 全部标为已读 */
  async function readAll() {
    await markAllMessagesRead()
    recentMessages.value.forEach(item => {
      item.isRead = true
    })
    unreadCount.value = 0
  }

  /**
   * 按 bizType/bizId 计算跳转路由。
   *
   * 权限校验由路由守卫与后端接口共同完成（FR-11.3）：
   * 此处只负责生成目标路由，无对应路由时返回 null 由调用方提示。
   * @param {{bizType?: string, bizId?: string|number}} message
   * @returns {object|null} Vue Router location 对象
   */
  function resolveRoute(message) {
    const generator = BIZ_ROUTE[message?.bizType]
    if (!generator) return null
    const bizId = message.bizId
    if (bizId === null || bizId === undefined || bizId === '') return null
    try {
      const target = generator(String(bizId))
      // 落地页据此显示「来自消息」提示条（界面规格 §7.1）；保留原 query（如库存预警 modelId）
      return {
        ...target,
        query: {
          ...(target.query || {}),
          fromMsg: '1',
          msgId: String(message.messageId ?? ''),
          msgTitle: message.title || ''
        }
      }
    } catch {
      return null
    }
  }

  /** 事件类型对应的图标名（组件内使用 <component :is> 渲染） */
  function iconOf(eventType) {
    return EVENT_ICON[eventType] || 'Bell'
  }

  /** 事件类型对应的标签样式 */
  function tagTypeOf(eventType) {
    return EVENT_TAG_TYPE[eventType] || 'info'
  }

  /** 清空（退出登录时调用） */
  function clear() {
    unreadCount.value = 0
    recentMessages.value = []
    seenIds.clear()
  }

  return {
    unreadCount,
    recentMessages,
    loading,
    fetchUnreadCount,
    fetchRecent,
    handleIncoming,
    readMessage,
    readAll,
    resolveRoute,
    iconOf,
    tagTypeOf,
    clear
  }
})

import { http } from '@/utils/request'
import { compact } from '@/utils'

/**
 * 站内消息 REST 接口（CLAUDE.md 2.3「站内消息接口」+ 需求 FR-11.5/11.6）。
 *
 * 历史消息一律走本接口，WebSocket 只负责实时推送新消息。
 */

/**
 * 分页查询本人消息，按推送时间倒序。
 * @param {{eventType?: string, isRead?: number, pageNum: number, pageSize: number}} query
 * @returns {Promise} data 为 PageResult<MessageVO>
 */
export function pageMessages(query) {
  return http.get('/messages', compact(query))
}

/** 查询本人未读数（供顶部角标） */
export function getUnreadCount() {
  return http.get('/messages/unread-count', null, { silent: true })
}

/**
 * 标记单条消息已读。
 * 仅可操作 receiver_id 为当前登录人的消息，越权后端返回 403。
 * @param {string|number} id 消息ID（后端 BIGINT 序列化为字符串）
 */
export function markMessageRead(id) {
  return http.patch(`/messages/${id}/read`)
}

/** 全部标为已读 */
export function markAllMessagesRead() {
  return http.patch('/messages/read-all')
}

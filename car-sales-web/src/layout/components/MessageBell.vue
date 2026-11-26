<template>
  <el-popover
    placement="bottom-end"
    :width="380"
    trigger="click"
    popper-class="message-bell__popper"
    @show="handleShow"
  >
    <template #reference>
      <el-badge
        :value="messageStore.unreadCount"
        :max="99"
        :hidden="messageStore.unreadCount === 0"
        class="message-bell"
      >
        <el-icon class="message-bell__icon"><Bell /></el-icon>
      </el-badge>
    </template>

    <div class="message-panel">
      <div class="message-panel__header">
        <span class="message-panel__title">站内消息</span>
        <el-button
          link
          type="primary"
          :disabled="messageStore.unreadCount === 0"
          @click="handleReadAll"
        >
          全部标为已读
        </el-button>
      </div>

      <el-scrollbar max-height="340px">
        <div v-loading="messageStore.loading" class="message-panel__body">
          <el-empty
            v-if="messageStore.recentMessages.length === 0"
            description="暂无消息"
            :image-size="60"
          />

          <div
            v-for="item in messageStore.recentMessages"
            :key="item.messageId"
            class="message-item"
            :class="{ 'message-item--unread': !item.isRead }"
            @click="handleClick(item)"
          >
            <div class="message-item__icon">
              <el-icon :size="18"><component :is="messageStore.iconOf(item.eventType)" /></el-icon>
            </div>

            <div class="message-item__content">
              <div class="message-item__title">
                <span class="message-item__text">{{ item.title || '站内消息' }}</span>
                <span v-if="!item.isRead" class="message-item__dot" />
              </div>
              <div class="message-item__summary">{{ item.content || '-' }}</div>
              <div class="message-item__time">{{ item.pushTime || '-' }}</div>
            </div>
          </div>
        </div>
      </el-scrollbar>

      <div class="message-panel__footer">
        <el-button link type="primary" @click="goMessageCenter">查看全部消息</el-button>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
/**
 * 顶栏消息铃铛（需求 FR-11.5 / 界面需求 8：铃铛 + 未读数角标 + 轻量提示）。
 *
 * - 展开时拉取最近消息与未读数；
 * - 点击条目标记已读并跳转业务详情，越权由路由守卫拦到 403（FR-11.3）；
 * - 新消息到达的轻量提示在 message store 中以 ElNotification 弹出，不打断当前操作。
 */
import { useRouter } from 'vue-router'
import { useMessageStore } from '@/store/message'
import { notify } from '@/utils/ui'

const router = useRouter()
const messageStore = useMessageStore()

/** 面板展开时刷新最近消息 */
function handleShow() {
  messageStore.fetchRecent()
}

/** 全部标为已读 */
async function handleReadAll() {
  try {
    await messageStore.readAll()
    notify.success('已全部标为已读')
  } catch {
    // 错误提示已由 axios 拦截器处理
  }
}

/**
 * 点击消息：标记已读 + 按 bizType/bizId 跳转。
 * 无对应路由（模块未开发）时提示而不是跳空白页（CLAUDE.md 2.7.1）。
 */
async function handleClick(item) {
  if (!item.isRead) {
    // 标记失败不阻断跳转，下次进入仍会提示未读
    messageStore.readMessage(item.messageId).catch(() => {})
  }

  const target = messageStore.resolveRoute(item)
  if (!target) {
    notify.warning('该消息关联的模块尚未开放')
    return
  }

  const resolved = router.resolve(target)
  // 目标路由不存在时兜底提示，避免跳到 404 后丢失上下文
  if (resolved.name === 'NotFound' || resolved.matched.length === 0) {
    notify.warning('该消息关联的页面尚未开放')
    return
  }

  router.push(target)
}

function goMessageCenter() {
  router.push('/messages')
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.message-bell {
  display: flex;
  align-items: center;
  cursor: pointer;

  &__icon {
    font-size: 18px;
    color: #5a5e66;

    &:hover {
      color: $color-primary;
    }
  }
}

.message-panel {
  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-bottom: 10px;
    border-bottom: 1px solid #ebeef5;
  }

  &__title {
    font-size: 14px;
    font-weight: 600;
    color: #303133;
  }

  &__body {
    min-height: 120px;
  }

  &__footer {
    padding-top: 8px;
    text-align: center;
    border-top: 1px solid #ebeef5;
  }
}

.message-item {
  display: flex;
  gap: 10px;
  padding: 10px 6px;
  cursor: pointer;
  border-bottom: 1px solid #f2f6fc;

  &:hover {
    background-color: #f5f7fa;
  }

  &--unread {
    background-color: #ecf5ff;

    &:hover {
      background-color: #d9ecff;
    }
  }

  &__icon {
    display: flex;
    flex-shrink: 0;
    align-items: flex-start;
    padding-top: 2px;
    color: $color-primary;
  }

  &__content {
    flex: 1;
    min-width: 0;
  }

  &__title {
    display: flex;
    gap: 6px;
    align-items: center;
  }

  &__text {
    overflow: hidden;
    font-size: 13px;
    font-weight: 600;
    color: #303133;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__dot {
    flex-shrink: 0;
    width: 6px;
    height: 6px;
    background-color: $color-danger;
    border-radius: 50%;
  }

  &__summary {
    display: -webkit-box;
    margin-top: 4px;
    overflow: hidden;
    font-size: 12px;
    line-height: 1.5;
    color: #606266;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
  }

  &__time {
    margin-top: 4px;
    font-size: 12px;
    color: #c0c4cc;
  }
}
</style>

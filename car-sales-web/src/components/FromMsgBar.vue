<template>
  <div v-if="visible" class="from-msg" role="status">
    <el-icon class="from-msg__icon"><Bell /></el-icon>
    <div class="from-msg__body">
      <div class="from-msg__main">
        <span class="from-msg__label">{{ labelText }}</span>
        <span v-if="msgTitle" class="from-msg__title">· {{ msgTitle }}</span>
      </div>
      <div v-if="subtitle" class="from-msg__sub">{{ subtitle }}</div>
    </div>
    <div class="from-msg__actions">
      <el-button link type="primary" @click="goMessageCenter">查看消息中心</el-button>
      <button type="button" class="from-msg__close" aria-label="关闭消息提示" @click="close">
        <el-icon><Close /></el-icon>
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, Close } from '@element-plus/icons-vue'

/**
 * 「来自消息」提示条（界面规格 §7）。
 *
 * 消息跳转时 store/message 的 resolveRoute 会在 query 上追加
 * fromMsg=1 / msgId / msgTitle；本组件据此显示提示条，
 * 关闭时用 router.replace 只去掉这三个参数（保留 id/modelId 等业务参数），
 * 本次停留不再出现、刷新也不再出现。
 *
 * 样式使用 index.scss 中的全局 `.from-msg` 公共类。
 */
const props = defineProps({
  /** 有消息标题时的前缀文案 */
  label: { type: String, default: '来自消息' },
  /** 无消息标题时的文案（缺省回退到 label） */
  untitledLabel: { type: String, default: '' },
  /** 可选副文案（12px） */
  subtitle: { type: String, default: '' }
})

const route = useRoute()
const router = useRouter()

const dismissed = ref(false)
const fromMsg = computed(() => route.query.fromMsg === '1')
const msgTitle = computed(() => route.query.msgTitle || '')
const visible = computed(() => fromMsg.value && !dismissed.value)
const labelText = computed(() =>
  msgTitle.value ? props.label : props.untitledLabel || props.label
)

// 同一页面实例再次从消息进入（例如换了 id）时重新显示
watch(
  () => [route.query.fromMsg, route.query.msgId, route.fullPath],
  () => {
    if (fromMsg.value) dismissed.value = false
  }
)

function cleanedQuery() {
  const next = { ...route.query }
  delete next.fromMsg
  delete next.msgId
  delete next.msgTitle
  return next
}

function close() {
  dismissed.value = true
  router.replace({ path: route.path, query: cleanedQuery() })
}

function goMessageCenter() {
  router.push('/messages')
}
</script>

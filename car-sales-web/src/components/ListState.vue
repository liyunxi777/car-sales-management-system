<template>
  <!-- 请求失败且从未成功：错误态与空态互斥，绝不显示「暂无数据」 -->
  <div v-if="error && !loaded" class="state-block">
    <el-icon class="state-block__icon"><WarningFilled /></el-icon>
    <div class="state-block__title">{{ errorTitle }}</div>
    <div class="state-block__desc">{{ errorDesc }}</div>
    <div class="state-block__actions">
      <el-button type="primary" :icon="Refresh" @click="emit('retry')">重试</el-button>
    </div>
  </div>
  <!-- 请求成功但无数据：区分初始无数据与筛选无结果 -->
  <div v-else-if="loaded" class="state-block list-empty">
    <el-empty :image-size="72" :description="title">
      <div class="state-block__desc">{{ description }}</div>
      <div v-if="$slots.default" class="state-block__actions">
        <slot />
      </div>
    </el-empty>
  </div>
</template>

<script setup>
/**
 * 列表空态 / 错误态统一区块（界面规格 §6.1 / §6.2）。
 *
 * 用法（放在 el-table 的 #empty 插槽）：
 * ```vue
 * <template #empty>
 *   <ListState :error="error" :loaded="loaded" :title="emptyTitle" :description="emptyDesc" @retry="load">
 *     <el-button v-if="hasFilter" @click="reset">清空筛选</el-button>
 *   </ListState>
 * </template>
 * ```
 * - 首次失败（error && !loaded）显示「加载失败 + 重试」；
 * - 成功但无数据（loaded）显示 el-empty 标题/说明与主操作；
 * - 首次加载中（!error && !loaded）留空，由 v-loading 遮罩表达。
 */
import { Refresh, WarningFilled } from '@element-plus/icons-vue'

defineProps({
  /** 最近一次请求是否失败（usePagination.error） */
  error: { type: Boolean, default: false },
  /** 是否至少成功加载过一次（usePagination.loaded） */
  loaded: { type: Boolean, default: false },
  /** 空态标题 */
  title: { type: String, default: '暂无数据' },
  /** 空态说明（12px 安全色） */
  description: { type: String, default: '' },
  /** 错误态标题 */
  errorTitle: { type: String, default: '加载失败' },
  /** 错误态说明 */
  errorDesc: { type: String, default: '列表加载失败，请检查网络后重试' }
})

const emit = defineEmits(['retry'])
</script>

<style scoped lang="scss">
.list-empty {
  min-height: 180px;

  :deep(.el-empty) {
    padding: 0;
  }
}
</style>

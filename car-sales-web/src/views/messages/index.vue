<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="事件类型">
          <el-select
            v-model="query.eventType"
            placeholder="全部"
            clearable
            style="width: 160px"
            @change="search"
          >
            <el-option
              v-for="item in eventOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="query.isRead"
            placeholder="全部"
            clearable
            style="width: 110px"
            @change="search"
          >
            <el-option label="未读" :value="0" />
            <el-option label="已读" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
        <el-form-item>
          <el-button type="success" plain :icon="Check" @click="readAll">全部已读</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 消息列表 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column label="事件" width="150">
          <template #default="{ row }">
            <el-tag :type="eventTagType(row.eventType)" size="small">{{
              eventLabel(row.eventType)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" width="150" show-overflow-tooltip />
        <el-table-column prop="content" label="内容" min-width="240" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.isRead === 1 ? 'info' : 'danger'" size="small" effect="plain">
              {{ row.isRead === 1 ? '已读' : '未读' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="pushTime" label="推送时间" width="160" />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openMessage(row)">查看</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            :title="hasFilter ? '没有符合筛选条件的消息' : '暂无消息'"
            :description="
              hasFilter ? '试试调整事件类型或已读状态' : '订单审核、收款、回访等动态会在这里通知你'
            "
            error-desc="消息列表加载失败，请检查网络后重试"
            @retry="load"
          >
            <el-button v-if="hasFilter" @click="reset">清空筛选</el-button>
            <el-button v-else @click="router.push('/dashboard')">返回首页</el-button>
          </ListState>
        </template>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="pagination.total"
          :page-sizes="pagination.pageSizes"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 站内消息中心页（需求 5.11，FR-11.5）。
 * 历史消息走 REST；WebSocket 推送的新消息由 layout 统一接收并更新未读数（store）。
 */
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Check, Refresh, Search } from '@element-plus/icons-vue'
import { pageMessages } from '@/api/message'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { useMessageStore } from '@/store/message'
import { notify } from '@/utils/ui'
import { DICT_CODE } from '@/utils/constants'
import ListState from '@/components/ListState.vue'

const router = useRouter()
const messageStore = useMessageStore()
const { options: eventOptions } = useDict(DICT_CODE.EVENT_TYPE)

const {
  tableData,
  loading,
  error,
  loaded,
  query,
  pagination,
  load,
  search,
  reset,
  handlePageChange,
  handleSizeChange
} = usePagination(pageMessages, { eventType: '', isRead: '' })

const hasFilter = computed(
  () => Boolean(query.eventType) || query.isRead === 0 || query.isRead === 1
)

// 事件类型编码 → 中文名映射
const eventLabelMap = computed(() => {
  const map = {}
  eventOptions.value.forEach(item => {
    map[item.value] = item.label
  })
  return map
})

function eventLabel(eventType) {
  return eventLabelMap.value[eventType] || eventType
}

function eventTagType(eventType) {
  return messageStore.tagTypeOf(eventType)
}

async function readAll() {
  try {
    await messageStore.readAll()
    notify.success('已全部标为已读')
    load()
  } catch {
    // 拦截器已提示
  }
}

async function openMessage(row) {
  // 未读则标记已读
  if (row.isRead !== 1) {
    try {
      await messageStore.readMessage(row.messageId)
      row.isRead = 1
    } catch {
      // 已读标记失败不阻断跳转
    }
  }
  // 按 bizType/bizId 跳转对应业务详情（越权由路由守卫+后端拦截）
  const location = messageStore.resolveRoute(row)
  if (!location) {
    notify.info('该消息无关联业务跳转')
    return
  }
  router.push(location)
}

onMounted(() => {
  load()
})
</script>

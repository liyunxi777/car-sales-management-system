<template>
  <div class="not-implemented">
    <el-result
      icon="info"
      :title="title"
      sub-title="该模块将在对应开发阶段落地，路由与权限已按需求 3.2 矩阵配置完成"
    >
      <template #extra>
        <el-descriptions :column="1" border class="not-implemented__meta">
          <el-descriptions-item label="路由名称">{{ routeName }}</el-descriptions-item>
          <el-descriptions-item label="路由路径">{{ routePath }}</el-descriptions-item>
          <el-descriptions-item label="当前角色">
            <el-tag type="primary">{{ roleLabel }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="允许角色">
            <template v-if="allowedRoles.length === 0">全部登录角色</template>
            <template v-else>
              <el-tag v-for="item in allowedRoles" :key="item" class="not-implemented__tag">
                {{ ROLE_NAME[item] || item }}
              </el-tag>
            </template>
          </el-descriptions-item>
        </el-descriptions>
        <el-button type="primary" class="not-implemented__back" @click="goBack"
          >返回上一页</el-button
        >
      </template>
    </el-result>
  </div>
</template>

<script setup>
/**
 * 模块占位页。
 *
 * 业务页面按里程碑分期开发（CLAUDE.md 1.5），未落地模块统一渲染本组件，
 * 使菜单可点击、路由权限可验证，同时明确告知用户当前进度，
 * 而不是展示空表格或假数据。落地后把 routes.js 中对应 component 换掉即可。
 */
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ROLE_NAME } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const title = computed(() => route.meta?.title || '功能开发中')
const routeName = computed(() => route.name || '-')
const routePath = computed(() => route.path)
const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '未登录')

/** 合并当前路由链上声明的角色限制 */
const allowedRoles = computed(() => {
  const roles = new Set()
  ;(route.matched || []).forEach(record => {
    const declared = record.meta?.roles
    if (Array.isArray(declared) && declared.length > 0) {
      declared.forEach(item => roles.add(item))
    }
  })
  return [...roles]
})

function goBack() {
  // 直接访问占位页时无历史可退，回首页兜底
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/dashboard')
  }
}
</script>

<style scoped lang="scss">
.not-implemented {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 60vh;

  &__meta {
    margin-bottom: 20px;
    text-align: left;
  }

  &__tag {
    margin-right: 6px;
  }

  &__back {
    margin-top: 16px;
  }
}
</style>

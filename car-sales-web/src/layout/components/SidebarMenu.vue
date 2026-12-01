<template>
  <el-scrollbar class="sidebar-menu">
    <el-menu
      :default-active="activeMenu"
      :collapse="collapsed"
      :collapse-transition="false"
      background-color="transparent"
      text-color="#b4bbc2"
      active-text-color="#f1e6cc"
      router
      unique-opened
    >
      <sidebar-item v-for="item in menuRoutes" :key="item.path" :item="item" base-path="/" />
    </el-menu>
  </el-scrollbar>
</template>

<script setup>
/**
 * 侧边菜单：按当前角色过滤路由（需求 FR-1.2 不同角色看到的菜单不同）。
 *
 * 过滤规则：
 * - `meta.hidden` 为 true 的路由不展示（详情页等）；
 * - `meta.roles` 非空且不包含当前角色时不展示；
 * - 子路由全部被过滤掉的父级菜单一并隐藏，避免出现空目录。
 */
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import SidebarItem from './SidebarItem.vue'
import { layoutRoutes } from '@/router/routes'
import { useUserStore } from '@/store/user'
import { hasRole } from '@/utils/permission'

defineProps({
  /** 菜单是否折叠 */
  collapsed: {
    type: Boolean,
    default: false
  }
})

const route = useRoute()
const userStore = useUserStore()

/** 当前高亮菜单：详情页等隐藏路由由其父级菜单保持高亮 */
const activeMenu = computed(() => route.meta?.activeMenu || route.path)

/** 判断单个路由记录当前角色是否可见 */
function isVisible(record) {
  const meta = record.meta || {}
  if (meta.hidden) return false
  return hasRole(userStore.role, meta.roles)
}

/** 递归过滤菜单树，剔除无权访问与隐藏项 */
function filterMenus(routes) {
  const result = []
  routes.forEach(record => {
    if (!isVisible(record)) return

    const children = Array.isArray(record.children) ? filterMenus(record.children) : []
    // 有子路由但全部被过滤掉时，该父级菜单不展示
    if (Array.isArray(record.children) && record.children.length > 0 && children.length === 0) {
      return
    }
    result.push({ ...record, children })
  })
  return result
}

const menuRoutes = computed(() => {
  const root = layoutRoutes[0]
  return root?.children ? filterMenus(root.children) : []
})
</script>

<style scoped lang="scss">
.sidebar-menu {
  height: 100%;
  background-color: transparent;

  :deep(.el-menu) {
    border-right: none;
  }

  :deep(.el-menu-item),
  :deep(.el-sub-menu__title) {
    height: 40px;
    line-height: 40px;
  }

  // 激活项：浅金背景 + 左侧金色竖条（对齐参考项目 nav-item.active）
  :deep(.el-menu-item.is-active) {
    background-color: rgba(201, 169, 106, 0.1) !important;
    box-shadow: inset 2px 0 0 #c9a96a;
  }

  :deep(.el-menu-item:hover),
  :deep(.el-sub-menu__title:hover) {
    background-color: rgba(255, 255, 255, 0.045) !important;
  }
}
</style>

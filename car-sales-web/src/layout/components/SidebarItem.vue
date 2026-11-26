<template>
  <!-- 有可见子菜单：渲染为可展开的子菜单 -->
  <el-sub-menu v-if="visibleChildren.length > 0" :index="fullPath">
    <template #title>
      <el-icon v-if="item.meta?.icon"><component :is="item.meta.icon" /></el-icon>
      <span>{{ item.meta?.title }}</span>
    </template>
    <sidebar-item
      v-for="child in visibleChildren"
      :key="child.path"
      :item="child"
      :base-path="fullPath"
    />
  </el-sub-menu>

  <!-- 叶子菜单：直接渲染菜单项 -->
  <el-menu-item v-else :index="fullPath">
    <el-icon v-if="item.meta?.icon"><component :is="item.meta.icon" /></el-icon>
    <template #title>{{ item.meta?.title }}</template>
  </el-menu-item>
</template>

<script setup>
/**
 * 菜单项递归组件。
 *
 * 路径解析规则：子路由 path 以 `/` 开头时视为绝对路径（如 `/stock/alert`、
 * `/contract/list`），否则与父级 basePath 拼接。绝对路径写法是为了与
 * `sql/dict.sql` 中 BizType 记录的跳转路径保持一致，保证消息点击跳转不 404。
 *
 * 注意：`basePath` 是**父级**的完整路径，本组件用「basePath + item.path」算出
 * 自身完整路径 `fullPath`，再把 `fullPath` 作为子项的 basePath 传下去。
 */
import { computed } from 'vue'
import { useUserStore } from '@/store/user'
import { hasRole } from '@/utils/permission'

const props = defineProps({
  /** 路由记录（routes.js 中的对象） */
  item: {
    type: Object,
    required: true
  },
  /** 父级完整路径，用于拼接子路由；顶级菜单传空串 */
  basePath: {
    type: String,
    default: ''
  }
})

const userStore = useUserStore()

/** 当前记录下的可见子菜单（已过滤权限与 hidden） */
const visibleChildren = computed(() => {
  const children = props.item.children || []
  return children.filter(child => {
    const meta = child.meta || {}
    if (meta.hidden) return false
    return hasRole(userStore.role, meta.roles)
  })
})

/** 本菜单项的完整访问路径 */
const fullPath = computed(() => joinPath(props.basePath, props.item.path))

/**
 * 拼接路由路径。
 * @param {string} base 父级完整路径，可为空串
 * @param {string} path 当前记录的 path，可为绝对路径
 * @returns {string} 以 `/` 开头的完整路径
 */
function joinPath(base = '', path = '') {
  // 绝对路径直接使用，不与父级拼接
  if (path.startsWith('/')) return path
  const normalizedBase = base.endsWith('/') ? base.slice(0, -1) : base
  const joined = `${normalizedBase}/${path}`
  // 折叠多余的斜杠（base 为空串时会得到 '//xxx'）
  return joined.replace(/\/{2,}/g, '/')
}
</script>

/**
 * 权限工具（CLAUDE.md 2.6：前端隐藏 + 后端拦截双重保障）。
 *
 * 角色常量以 `utils/constants.js` 的 ROLE 为准，避免散落字符串。
 */

import { useUserStore } from '@/store/user'

/**
 * 判断角色是否在允许列表内。
 * @param {string} role 待判定角色
 * @param {string[]} roles 允许的角色列表；为空或不传表示不限制
 * @returns {boolean}
 */
export function hasRole(role, roles) {
  if (!roles || roles.length === 0) return true
  return roles.includes(role)
}

/**
 * 注册 v-permission 指令：无权限时移除元素，用于按钮级控制。
 *
 * 用法：`<el-button v-permission="[ROLE.ADMIN]">审核</el-button>`
 * 传空数组或不传表示不限制。指令在 mounted 阶段读取 user store，
 * 因此要求 Pinia 已在 `app.use(createPinia())` 之后安装。
 */
export function setupPermission(app) {
  app.directive('permission', {
    mounted(el, binding) {
      const allowed = binding.value
      if (!allowed || allowed.length === 0) return
      const userStore = useUserStore()
      if (!hasRole(userStore.role, allowed)) {
        el.parentNode?.removeChild(el)
      }
    }
  })
}

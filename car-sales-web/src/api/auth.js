import { http } from '@/utils/request'

/**
 * 登录与权限（需求 5.1，接口路径对应后端 AuthInterceptor 排除的 `/api/auth/**`）。
 *
 * 注意：后端登录接口尚未实现，以下路径按 CLAUDE.md 2.3 REST 规范与
 * 拦截器排除规则约定，后端落地时如有调整须同步修改本文件。
 */

/**
 * 登录。
 * @param {{account: string, password: string}} data 账号密码
 * @returns {Promise} 响应 data 含 token 与员工基本信息
 */
export function login(data) {
  return http.post('/auth/login', data)
}

/** 退出登录（服务端失效 tokenVersion 或清理会话） */
export function logout() {
  return http.post('/auth/logout', null, { silent: true })
}

/** 获取当前登录人信息（刷新页面后恢复登录态） */
export function getCurrentUser() {
  return http.get('/auth/current-user')
}

/**
 * 修改本人密码（FR-1.5 / FR-8.2，必须验证原密码）。
 * @param {{oldPassword: string, newPassword: string}} data
 */
export function changePassword(data) {
  return http.post('/auth/change-password', data)
}

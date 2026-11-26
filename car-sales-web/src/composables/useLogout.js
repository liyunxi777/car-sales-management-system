import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { useMessageStore } from '@/store/message'
import { useDictStore } from '@/store/dict'
import { messageSocket } from '@/websocket'

/**
 * 退出登录组合式函数。
 *
 * 集中处理退出时的清理步骤，避免各调用点遗漏（CLAUDE.md 2.7.1：
 * 清除登录态时须同时关闭 WebSocket 连接）：
 * 1. 通知后端失效会话（失败也继续清理，避免用户卡死）；
 * 2. 清空用户态、消息未读数与字典缓存；
 * 3. 关闭 WebSocket 连接；
 * 4. 跳登录页。
 *
 * 单独成文件而非放在 `router/index.js`：布局组件需要调用它，
 * 而路由表又懒加载布局，放一起会形成循环引用。
 */
export function useLogout() {
  const router = useRouter()
  const userStore = useUserStore()
  const messageStore = useMessageStore()
  const dictStore = useDictStore()

  /**
   * 执行退出并跳转登录页。
   * @param {string} [redirect] 登录后希望回到的路径，默认不带
   */
  async function logout(redirect) {
    try {
      await userStore.logout()
    } finally {
      messageStore.clear()
      dictStore.clear()
      messageSocket.close()
      router.push(redirect ? { path: '/login', query: { redirect } } : '/login')
    }
  }

  return { logout }
}

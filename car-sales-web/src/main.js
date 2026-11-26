import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import 'element-plus/dist/index.css'
import '@/assets/styles/index.scss'

import App from './App.vue'
import router from './router'
import { setupPermission } from '@/utils/permission'
import { setupMessageSocket } from '@/websocket'

const app = createApp(App)

// 全局注册 Element Plus 图标（菜单、消息角标等处按名称使用）
for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, component)
}

// Pinia 必须先于 router 安装：路由守卫中会用到 store
app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn, size: 'default' })

// v-permission 指令：按角色控制按钮级显隐（与后端 @RequireRole 双重保障）
setupPermission(app)

// WebSocket 客户端：注册 401/退出登录与页面可见性监听（连接在登录后由 store 触发）
setupMessageSocket()

app.mount('#app')

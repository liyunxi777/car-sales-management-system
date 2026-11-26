import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * Vite 配置。
 *
 * 代理说明（对应 CLAUDE.md 四、常用命令）：
 * - `/api`   → 后端 REST 接口（Spring Boot 8080，全局前缀 /api）
 * - `/ws`    → WebSocket 端点（/ws/messages），必须开 `ws: true` 才能升级协议
 * - `/files` → 上传的图片/合同附件静态资源（后端 WebMvcConfig 映射）
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_PROXY_TARGET || 'http://localhost:8080'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    },
    server: {
      host: '0.0.0.0',
      port: Number(env.VITE_PORT) || 5173,
      open: false,
      proxy: {
        '/api': { target, changeOrigin: true },
        '/ws': { target, ws: true, changeOrigin: true },
        '/files': { target, changeOrigin: true }
      }
    },
    build: {
      outDir: 'dist',
      sourcemap: false,
      chunkSizeWarningLimit: 1500,
      rollupOptions: {
        output: {
          // 按依赖拆包，避免单个 vendor 过大。
          // echarts 暂不配置手动分包：统计模块（三期）尚未引用，
          // 提前配置会产生空 chunk 警告，届时再补 `echarts: ['echarts']`。
          manualChunks: {
            vue: ['vue', 'vue-router', 'pinia'],
            elementPlus: ['element-plus', '@element-plus/icons-vue']
          }
        }
      }
    }
    // 说明：不使用 scss additionalData 全局注入 variables，
    // 否则与文件内的显式 `@use` 会重复加载同一模块导致 Sass 报错；
    // 需要变量/混入的组件请自行 `@use "@/assets/styles/variables.scss" as *;`
  }
})

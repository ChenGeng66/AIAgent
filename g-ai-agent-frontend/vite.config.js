import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Vite 配置
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    open: true,
    proxy: {
      // 将 /api 前缀代理到后端地址，解决本地跨域问题
      '/api': {
        target: 'http://localhost:8123',
        changeOrigin: true
      }
    }
  }
})

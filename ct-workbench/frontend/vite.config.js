import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  base: process.env.VITE_PUBLIC_BASE || '/',
  plugins: [vue()],
  server: {
    proxy: {
      '/api': {
        target: process.env.VITE_CT_BACKEND_URL || 'http://127.0.0.1:8088',
        changeOrigin: true
      }
    }
  }
})

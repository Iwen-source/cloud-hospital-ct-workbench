import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/auth-service': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/appointment-service': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/clinical-service': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/imaging-service': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/ai-gateway-service': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd())
  const baseApi = env.VITE_APP_BASE_API || '/dev-api'
  const proxyTarget = env.VITE_APP_PROXY_TARGET || 'http://localhost:8080'
  // baseApi 来自 .env，转义正则元字符并要求其后为 / 或结尾，避免 /dev-api 命中 /dev-apifoo
  const baseApiPattern = new RegExp('^' + baseApi.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '(?=/|$)')
  return {
    base: './',
    plugins: [vue()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, './src')
      },
      extensions: ['.js', '.json', '.vue']
    },
    server: {
      host: '0.0.0.0',
      port: Number(env.VITE_APP_PORT) || 8090,
      open: true,
      proxy: {
        [baseApi]: {
          target: proxyTarget,
          changeOrigin: true,
          rewrite: (p) => p.replace(baseApiPattern, '')
        },
        '/profile': {
          target: proxyTarget,
          changeOrigin: true
        }
      }
    },
    build: {
      outDir: 'dist',
      sourcemap: false,
      chunkSizeWarningLimit: 2048,
      rollupOptions: {
        output: {
          manualChunks: {
            vue: ['vue', 'vue-router', 'pinia'],
            'element-plus': ['element-plus', '@element-plus/icons-vue']
          }
        }
      }
    }
  }
})

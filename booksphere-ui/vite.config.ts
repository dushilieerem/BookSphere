import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.js.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    // 🌟 核心配置：开启代理
    proxy: {
      // 当请求路径以 /api 开头时
      '/api': {
        // 转发的目标后端地址
        target: 'http://localhost:8081',
        // 允许跨域
        changeOrigin: true,
        // 路径重写：把路径里的 /api 删掉再发给后端
        // 例如：/api/book/list -> http://localhost:8081/book/list
        rewrite: (path) => path.replace(/^\/api/, ''),
        
        // 🌟 针对流式响应（SSE）的特殊配置
        configure: (proxy, _options) => {
          proxy.on('error', (err, _req, _res) => {
            console.log('proxy error', err);
          });
          proxy.on('proxyReq', (proxyReq, req, _res) => {
            // console.log('Sending Request to the Target:', req.method, req.url);
          });
          proxy.on('proxyRes', (proxyRes, req, _res) => {
            // console.log('Received Response from the Target:', proxyRes.statusCode, req.url);
          });
        },
      }
    }
  }
})
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Khi dev, chuyển /api sang backend Spring Boot để không phải cấu hình CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})

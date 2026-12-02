import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    host: true,          // Cloud Shell / Codespaces 미리보기에서 접속 가능하도록
    port: 5173,
    allowedHosts: true,  // 미리보기 도메인(*.cloudshell.dev 등) 허용
    proxy: {
      '/api': 'http://localhost:8080', // 개발 중 API 는 Spring 서버로 전달 (CORS 불필요)
    },
  },
});

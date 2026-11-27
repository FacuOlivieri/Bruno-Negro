import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// El navegador siempre llama a /gw/...; en desarrollo Vite lo reenvía al API Gateway (sin CORS).
const proxy = {
  '/gw': {
    target: process.env.GATEWAY_URL || 'http://localhost:8085',
    changeOrigin: true,
    rewrite: (path) => path.replace(/^\/gw/, ''),
  },
};

export default defineConfig({
  plugins: [react()],
  server: { proxy },
  preview: { proxy },
});

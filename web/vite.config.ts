/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const server = process.env.ATOK_SERVER_URL ?? 'http://localhost:8080';
const simulator = process.env.AYDES_SIM_URL ?? 'http://localhost:8090';

export default defineConfig({
  plugins: [react()],
  // Relative base so the same build works behind nginx, GitHub Pages or a sub path.
  base: './',
  server: {
    port: 5173,
    proxy: {
      '/api': { target: server, changeOrigin: true },
      '/ogc': { target: server, changeOrigin: true },
      '/sim': { target: simulator, changeOrigin: true },
    },
  },
  worker: { format: 'es' },
  build: {
    chunkSizeWarningLimit: 2500,
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test-setup.ts'],
    css: false,
  },
});

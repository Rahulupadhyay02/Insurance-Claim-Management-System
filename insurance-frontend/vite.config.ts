import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

// In development, /api calls go to the Spring Boot server on port 8080.
// In production the backend serves this app itself, so /api is the same origin.
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/swagger-ui': 'http://localhost:8080',
      '/v3': 'http://localhost:8080',
    },
  },
  build: { sourcemap: false, chunkSizeWarningLimit: 600 },
});

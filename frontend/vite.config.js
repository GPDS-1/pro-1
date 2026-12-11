import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En el servidor el frontend vive en /pro-1/ y la API en /pro-1-api/ (mismo dominio, sin CORS).
// En local, Vite reenvía /pro-1-api/* al backend en localhost:8080 quitando el prefijo,
// igual que lo hace nginx en el EC2.
// VITE_BASE permite publicar otra copia en otra ruta (ambiente test: /test/pro-1/).
export default defineConfig({
  base: process.env.VITE_BASE || '/pro-1/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/pro-1-api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/pro-1-api/, ''),
      },
    },
  },
})

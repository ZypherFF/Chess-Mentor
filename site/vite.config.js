import { defineConfig } from 'vite'
import tailwindcss from '@tailwindcss/vite'

// base './' deixa o build funcionar em qualquer hospedagem estática
// (GitHub Pages em subpasta, Vercel, Netlify, Cloudflare Pages...).
export default defineConfig({
  base: './',
  plugins: [tailwindcss()],
  build: { target: 'es2020', assetsInlineLimit: 0 },
})

import { defineConfig } from 'vite'
import tailwindcss from '@tailwindcss/vite'

// A base of './' lets the build work on any static host
// (GitHub Pages subfolder, Vercel, Netlify, Cloudflare Pages...).
export default defineConfig({
  base: './',
  plugins: [tailwindcss()],
  build: { target: 'es2020', assetsInlineLimit: 0 },
})

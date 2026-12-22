import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  base: './',
  build: {
    // built assets are served by Spring Boot from the executable jar
    outDir: '../src/main/resources/static',
    emptyOutDir: true
  }
})

import { svelte } from '@sveltejs/vite-plugin-svelte';
import { defineConfig } from 'vite';

// The build's day, shown on the About page (the web app has no other version).
const BUILD_VERSION = new Date().toISOString().slice(0, 10);

export default defineConfig({
  base: './',
  plugins: [svelte()],
  define: { __BUILD_VERSION__: JSON.stringify(BUILD_VERSION) },
  optimizeDeps: { exclude: ['@sqlite.org/sqlite-wasm'] },
  worker: { format: 'es' },
});

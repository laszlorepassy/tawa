import { svelte } from '@sveltejs/vite-plugin-svelte';
import { defineConfig } from 'vite';

export default defineConfig({ base: './', plugins: [svelte()], optimizeDeps: { exclude: ['@sqlite.org/sqlite-wasm'] }, worker: { format: 'es' } });

import { createHash } from 'node:crypto';
import { readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { join, relative, resolve } from 'node:path';
import { svelte } from '@sveltejs/vite-plugin-svelte';
import { defineConfig, type Plugin } from 'vite';
import { buildServiceWorker } from './src/pwa/precache.ts';

// The build's day, shown on the About page (the web app has no other version).
const BUILD_VERSION = new Date().toISOString().slice(0, 10);

const filesUnder = (folder: string, base = folder): string[] =>
  readdirSync(folder).flatMap((name) => {
    const path = join(folder, name);
    return statSync(path).isDirectory() ? filesUnder(path, base) : [relative(base, path).split('\\').join('/')];
  });

/**
 * Fills in public/sw.js once the build is written: the Vite files (their hashed names too), the page's files, and a cache
 * name made of the hash of all of them. The worker is then the one that is in dist/, and it is never edited by hand.
 */
const precacheServiceWorker = (): Plugin => {
  let outDir = resolve('dist');
  return {
    name: 'tawa-precache-service-worker',
    apply: 'build',
    configResolved(config) {
      outDir = resolve(config.root, config.build.outDir);
    },
    closeBundle() {
      const template = readFileSync(join(outDir, 'sw.js'), 'utf8');
      const files = filesUnder(outDir).filter((file) => file !== 'sw.js');
      const hash = createHash('sha256').update(template);
      for (const file of files.sort()) {
        hash.update(file);
        hash.update(readFileSync(join(outDir, file)));
      }
      writeFileSync(join(outDir, 'sw.js'), buildServiceWorker(template, files, hash.digest('hex')));
    },
  };
};

export default defineConfig({
  base: './',
  plugins: [svelte(), precacheServiceWorker()],
  define: { __BUILD_VERSION__: JSON.stringify(BUILD_VERSION) },
  optimizeDeps: { exclude: ['@sqlite.org/sqlite-wasm'] },
  worker: { format: 'es' },
});

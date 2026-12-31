// The build's part of the service worker (public/sw.js is the template): the cache name, which is 'tawa-' and a hash of
// the build's files, so that a new build is a new cache and an unchanged one keeps the old; and the list of the files to
// keep offline, the hashed assets included. Pure: vite.config.ts reads the folder and writes the result.

const SW_NAME = 'sw.js';
const CACHE_MARKER = '__TAWA_CACHE__';
const FILES_MARKER = '__TAWA_FILES__';

/** The cache name of a build. The digest is the hash of the template and of every file of the build. */
export const cacheNameOf = (digest: string): string => `tawa-${digest.slice(0, 12)}`;

/**
 * The files the worker keeps, as the page asks for them: relative to the worker's folder, the page as './' (the site
 * redirects /index.html to /, and a redirected response is refused when it answers a page load). The worker itself and
 * the source maps are not kept.
 */
export const precacheList = (files: readonly string[]): string[] =>
  files
    .filter((file) => file !== SW_NAME && !file.endsWith('.map'))
    .map((file) => (file === 'index.html' ? './' : file))
    .sort();

/** The worker's text with its two markers put in place. */
export const buildServiceWorker = (template: string, files: readonly string[], digest: string): string => {
  if (!template.includes(CACHE_MARKER) || !template.includes(FILES_MARKER)) {
    throw new Error('The service worker template has no markers');
  }
  const list = JSON.stringify(precacheList(files), null, 2);
  return template.split(CACHE_MARKER).join(cacheNameOf(digest)).split(FILES_MARKER).join(list);
};

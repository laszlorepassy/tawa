// Makes src/texts.json from Android's strings.xml files and web-texts.json, by the rules of GenerateTexts in shared/build.gradle.kts.
import { readFileSync, writeFileSync } from 'node:fs';

const res = new URL('../../shared/src/androidMain/res/', import.meta.url);
const entities = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'" };

const unescape = (raw) =>
  raw
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1')
    .replace(/&(#x[0-9a-fA-F]+|#\d+|\w+);/g, (m, e) =>
      e[0] === '#' ? String.fromCodePoint(Number('0' + e.slice(1))) : (entities[e] ?? m))
    .trim()
    .replace(/\s+/g, ' ')
    .replace(/\\(u[0-9a-fA-F]{4}|.)/g, (_, c) =>
      c.length > 1 ? String.fromCharCode(parseInt(c.slice(1), 16)) : c === 'n' ? '\n' : c === 't' ? '\t' : c);

function read(folder) {
  const xml = readFileSync(new URL(`${folder}/strings.xml`, res), 'utf8').replace(/<!--[\s\S]*?-->/g, '');
  const texts = {};
  for (const [, name, body] of xml.matchAll(/<string name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) {
    texts[name] = unescape(body);
  }
  for (const [, name, body] of xml.matchAll(/<plurals name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g)) {
    texts[name] = Object.fromEntries(
      [...body.matchAll(/<item quantity="(\w+)"[^>]*>([\s\S]*?)<\/item>/g)].map(([, q, t]) => [q, unescape(t)]));
  }
  return texts;
}

// Texts only this app has, in web-texts.json: {en, hu}.
const own = JSON.parse(readFileSync(new URL('web-texts.json', import.meta.url), 'utf8'));
const en = { ...read('values'), ...own.en };
writeFileSync(new URL('../src/texts.json', import.meta.url),
  JSON.stringify({ en, hu: { ...en, ...read('values-hu'), ...own.hu } }, null, 1) + '\n');
console.log(`${Object.keys(en).length} texts`);

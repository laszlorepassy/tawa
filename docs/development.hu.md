# Fejlesztés

Az app a `web-ts` mappában van (TypeScript, Svelte 5, Vite, SQLite a böngészőben), a szinkron közvetítője a [`relay`](../relay/README.md) mappában. Csak Node.js kell hozzá. A korábbi Kotlin appok az `archive` ágon vannak; ahol egy megjegyzés `.kt` fájlt nevez meg, az ott található.

A `web-ts` mappában:

| Parancs | Mit csinál |
| --- | --- |
| `npm install` | letölti a könyvtárakat |
| `npm run dev` | elindítja az appot a http://localhost:5173 címen |
| `npm run check` | ellenőrzi a típusokat (a `.svelte` fájlokon belülieket nem) |
| `npm test` | lefuttatja a teszteket |
| `npm run build` | a `dist` mappába fordít |

A service worker csak a lefordított appban fut: `npm run build`, majd `npx vite preview`.

A szövegek a `src/texts.json` fájlban vannak, angolul és magyarul.

## Kiadás

Az appot a Cloudflare szolgálja ki, lásd `wrangler.jsonc`. Egyszer be kell jelentkezni (`npx wrangler@4 login`), utána:

```
npm test
npm run build
npx wrangler@4 deploy
```

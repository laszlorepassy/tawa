# Development

The app is in `web-ts` (TypeScript, Svelte 5, Vite, SQLite in the browser), the relay of the sync in [`relay`](../relay/README.md). Node.js is all that is needed. The earlier Kotlin apps are on the `archive` branch; comments that name a `.kt` file mean a file there.

In `web-ts`:

| Command | What it does |
| --- | --- |
| `npm install` | gets the libraries |
| `npm run dev` | runs the app at http://localhost:5173 |
| `npm run check` | checks the types (not those inside `.svelte` files) |
| `npm test` | runs the tests |
| `npm run build` | builds into `dist` |

The service worker only runs in the built app: try it with `npm run build`, then `npx vite preview`.

The texts are in `src/texts.json`, in English and Hungarian.

## Publishing

The app is served by Cloudflare, see `wrangler.jsonc`. Signed in once with `npx wrangler@4 login`:

```
npm test
npm run build
npx wrangler@4 deploy
```

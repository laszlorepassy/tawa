# Tawa relay

Phones and PCs cannot reach each other directly, so they meet here. The relay passes encrypted messages on between the
devices that share a code, up to ten at a time, and keeps the last state sent, encrypted, for those that connect
later; 90 days without a connection, and it is deleted. It cannot read the messages, and it has no accounts. It fits in the free plan of Cloudflare Workers.

The clients use it sparingly, to stay in the free plan with many users. By estimate, 1000 users with three devices each
take about a third of the daily allowance of requests and written rows: a stored state is one written row, a device
alone sends at most every five minutes, and the sign of life of a browser does not wake the relay.

**Users of the app have nothing to do here.** The author's relay is at `tawa-sync.repassylaszlo.hu`, and the builds use
it. The rest of this page is for those who want a relay of their own, for example for their own version of Tawa.

## Your own relay

You need Node.js and a free account at [Cloudflare](https://dash.cloudflare.com/sign-up), with its e-mail address
confirmed. No card is needed.

1. `wrangler.jsonc` has the author's address, which only his account can use. Choose yours:
   - **An address from Cloudflare**, the simplest. Delete the `routes` line and set `workers_dev` to `true`.
   - **Your own domain**, if Cloudflare manages it. Leave `workers_dev` as `false`, and write the name you want, such as
     `tawa-sync.example.com`, in place of the `pattern` in `routes`. The deployment makes the DNS record and the
     certificate.
2. In this folder run `npx wrangler@4 login`, and allow the access in the browser.
3. Run `npx wrangler@4 deploy`. For an address from Cloudflare it asks the first time for a `workers.dev` subdomain: any
   free name will do. It prints the address, such as `https://tawa-relay.NAME.workers.dev`.
4. Put the address into `gradle.properties`, with `wss` in place of `https`:
   `tawa.syncRelay=wss://tawa-relay.NAME.workers.dev`
5. Build the apps again, and install them on all your devices: only those with the same relay can meet.

After a change in `relay.js` only step 3 is needed.

## Reminders of the closed web app

With a key of its own the relay also sends the web app a push at the times of its reminders, if the user turned that on.
It learns those times and the address of the browser's push service, nothing else. In this folder, once:

```
node make-push-key.js | npx wrangler@4 secret put VAPID_KEY
npx wrangler@4 deploy
```

Without the key the web app does not offer it.

## Trying it

`npx wrangler@4 dev` runs the relay on this computer, at `ws://localhost:8787`. Opened in a browser, a relay that works
says *Not found*: it only talks to the apps.

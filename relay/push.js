// The reminders of the web app while it is closed (Web Push). The app gives its subscription and the times of its
// reminders; at each time an empty push goes to it. Nothing but the times comes here: no names, no texts. The page's
// service worker puts together what the notification says, from what the app left in the browser.
// web/src/.../WebPush.kt is its client.
import { DurableObject } from "cloudflare:workers";

const PATH = /^\/push\/([0-9a-f]{64})$/;
const MAX_TIMES = 200;
// Later times than this are not kept: the app sends the list again whenever it is open.
const HORIZON_MS = 31 * 24 * 60 * 60 * 1000;
// A time this old is not worth a push any more.
const STALE_MS = 10 * 60 * 1000;
// Only the push services of the browsers, so that nobody can make the relay call an address of their choice.
const SERVICES = [".push.apple.com", "fcm.googleapis.com", ".push.services.mozilla.com", ".notify.windows.com"];
const CORS = { "Access-Control-Allow-Origin": "*" };

const answer = (status, body = null, headers = {}) => new Response(body, { status, headers: { ...CORS, ...headers } });

/**
 * The requests under /push. `VAPID_KEY` is the private key as a JWK, a secret; without it there is no push. The app
 * only uses requests a browser sends without asking first (no OPTIONS), so that each is one request of the plan.
 */
export async function push(request, env) {
  const path = new URL(request.url).pathname;
  if (!env.VAPID_KEY) return answer(404, "No push");
  if (path === "/push/key" && request.method === "GET") {
    return answer(200, publicKey(JSON.parse(env.VAPID_KEY)), { "Cache-Control": "max-age=86400" });
  }
  const found = PATH.exec(path);
  if (!found) return answer(404, "Not found");
  if (request.method !== "POST") return answer(405);
  const wanted = await request.json().catch(() => null);
  if (!isAllowed(wanted?.endpoint, env) || !Array.isArray(wanted.times)) return answer(400, "Bad request");
  const now = Date.now();
  const times = wanted.times
    .filter((time) => Number.isFinite(time) && time > now && time < now + HORIZON_MS)
    .sort((one, other) => one - other)
    .slice(0, MAX_TIMES);
  // No time left means: forget this one.
  await env.PUSH.get(env.PUSH.idFromName(found[1])).plan(wanted.endpoint, times);
  return answer(204);
}

function isAllowed(endpoint, env) {
  let url;
  try {
    url = new URL(endpoint);
  } catch {
    return false;
  }
  // For trying it on this computer, see README.md.
  if (env.PUSH_TEST_HOST && url.host === env.PUSH_TEST_HOST) return true;
  return url.protocol === "https:" &&
    SERVICES.some((name) => (name.startsWith(".") ? url.hostname.endsWith(name) : url.hostname === name));
}

/** One subscription: its address and the times still to come. Nothing is kept once none is left. */
export class Push extends DurableObject {
  async plan(endpoint, times) {
    if (times.length === 0) return this.forget();
    // One value and one alarm: two written rows.
    await this.ctx.storage.put("plan", { endpoint, times });
    await this.ctx.storage.setAlarm(times[0]);
  }

  async forget() {
    await this.ctx.storage.deleteAlarm();
    await this.ctx.storage.deleteAll();
  }

  async alarm() {
    const plan = await this.ctx.storage.get("plan");
    if (!plan) return this.forget();
    const now = Date.now();
    const later = plan.times.filter((time) => time > now);
    const isDue = plan.times.some((time) => time <= now && time > now - STALE_MS);
    // A failed push is not tried again: the next time will be.
    const status = isDue ? await send(plan.endpoint, this.env).catch(() => 0) : 0;
    // The app may have sent a plan, or forgotten this one, during the push: what is stored now is the newer word, and
    // this one must not write the old endpoint and times back over it, nor recreate what was forgotten.
    const current = await this.ctx.storage.get("plan");
    if (JSON.stringify(current ?? null) !== JSON.stringify(plan)) return;
    // The subscription has ended.
    if (status === 404 || status === 410) return this.forget();
    await this.plan(plan.endpoint, later);
  }
}

/** A push without a message, signed as VAPID (RFC 8292) says. Returns the status of the push service. */
async function send(endpoint, env) {
  const jwk = JSON.parse(env.VAPID_KEY);
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
  const claims = {
    aud: new URL(endpoint).origin,
    exp: Math.floor(Date.now() / 1000) + 12 * 60 * 60,
    sub: "https://tawa.repassylaszlo.hu",
  };
  const part = (value) => base64url(new TextEncoder().encode(JSON.stringify(value)));
  const unsigned = `${part({ typ: "JWT", alg: "ES256" })}.${part(claims)}`;
  const signature = await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" }, key, new TextEncoder().encode(unsigned));
  const response = await fetch(endpoint, {
    method: "POST",
    headers: {
      Authorization: `vapid t=${unsigned}.${base64url(new Uint8Array(signature))}, k=${publicKey(jwk)}`,
      TTL: "3600",
      Urgency: "high",
    },
  });
  return response.status;
}

/** The uncompressed point of the key, as `applicationServerKey` wants it. */
function publicKey(jwk) {
  const bytes = (text) => Uint8Array.from(atob(text.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
  return base64url(new Uint8Array([4, ...bytes(jwk.x), ...bytes(jwk.y)]));
}

function base64url(bytes) {
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

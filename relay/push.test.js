// The alarm of the push subscription while a push is sent: a plan or a forget that arrives during the send wins.
// Run with `node --test` in this folder. No dependencies: the storage is a fake, and the worker's own module is a stub.
import { test } from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";

const STUB = "data:text/javascript,export class DurableObject { constructor(ctx, env) { this.ctx = ctx; this.env = env; } }";
registerHooks({
  resolve(specifier, context, nextResolve) {
    if (specifier === "cloudflare:workers") return { url: STUB, shortCircuit: true };
    return nextResolve(specifier, context);
  },
});
const { Push } = await import("./push.js");

const HOUR = 60 * 60 * 1000;
const OLD = "https://web.push.apple.com/old";
const NEW = "https://web.push.apple.com/new";

class FakeStorage {
  values = new Map();
  alarm = null;
  async get(key) {
    return this.values.has(key) ? structuredClone(this.values.get(key)) : undefined;
  }
  async put(key, value) {
    this.values.set(key, structuredClone(value));
  }
  async setAlarm(time) {
    this.alarm = time;
  }
  async deleteAlarm() {
    this.alarm = null;
  }
  async deleteAll() {
    this.values.clear();
    this.alarm = null;
  }
}

const vapid = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
const env = { VAPID_KEY: JSON.stringify(await crypto.subtle.exportKey("jwk", vapid.privateKey)) };

/** Replaces the push service: `during` runs while the push is on its way, and the answer is `status`. */
function withPushService(status, during, run) {
  const real = globalThis.fetch;
  globalThis.fetch = async () => {
    await during();
    return new Response(null, { status });
  };
  return run().finally(() => {
    globalThis.fetch = real;
  });
}

function setUp(plan) {
  const storage = new FakeStorage();
  const object = new Push({ storage }, env);
  if (plan) storage.values.set("plan", plan);
  return { storage, object };
}

test("a plan that arrives during the push is not overwritten by the old one", async () => {
  const due = Date.now() - 1000;
  const { storage, object } = setUp({ endpoint: OLD, times: [due] });
  const newer = [Date.now() + HOUR];
  await withPushService(201, () => object.plan(NEW, newer), () => object.alarm());
  assert.deepEqual(storage.values.get("plan"), { endpoint: NEW, times: newer });
  assert.equal(storage.alarm, newer[0]);
});

test("a forget that arrives during the push is not undone by writing the old plan back", async () => {
  const due = Date.now() - 1000;
  const { storage, object } = setUp({ endpoint: OLD, times: [due, Date.now() + HOUR] });
  await withPushService(201, () => object.forget(), () => object.alarm());
  assert.equal(storage.values.has("plan"), false);
  assert.equal(storage.alarm, null);
});

test("without a change during the push, the times still to come are kept", async () => {
  const due = Date.now() - 1000;
  const later = Date.now() + HOUR;
  const { storage, object } = setUp({ endpoint: OLD, times: [due, later] });
  await withPushService(201, () => {}, () => object.alarm());
  assert.deepEqual(storage.values.get("plan"), { endpoint: OLD, times: [later] });
  assert.equal(storage.alarm, later);
});

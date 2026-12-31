// The relay between the devices of one person. It passes their encrypted messages on to each other while they are
// connected, and keeps the last one it was asked to keep for those that connect later. It cannot read any of them.
// It also wakes the closed web app at the times of its reminders, see push.js.
// web-ts/src/sync/relay.ts is its client.
import { DurableObject } from "cloudflare:workers";
import { push } from "./push.js";

export { Push } from "./push.js";

const PATH = /^\/room\/([0-9a-f]{64})\/([0-9a-f]{32})$/;
const MAX_BYTES = 4 * 1024 * 1024;
const MAX_DEVICES = 10;
const TOO_BIG = 1009;
const REPLACED = 4000;
// A row of the database holds at most 2 MB.
const PART_BYTES = 1024 * 1024;
// What is kept is forgotten when no device has connected for this long.
const KEPT_FOR_MS = 90 * 24 * 60 * 60 * 1000;
const A_DAY_MS = 24 * 60 * 60 * 1000;

export default {
  async fetch(request, env) {
    if (new URL(request.url).pathname.startsWith("/push/")) return push(request, env);
    const found = PATH.exec(new URL(request.url).pathname);
    if (!found) return new Response("Not found", { status: 404 });
    if (request.headers.get("Upgrade") !== "websocket") return new Response("WebSocket only", { status: 426 });
    return env.ROOMS.get(env.ROOMS.idFromName(found[1])).fetch(request);
  },
};

/** The devices that share a code. It sleeps while nothing is said, and the connections stay open: nothing may be kept in its fields. */
export class Room extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    // The browser's sign of life is answered without waking the room.
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair("keep-alive", "keep-alive"));
  }

  async fetch(request) {
    const device = PATH.exec(new URL(request.url).pathname)[2];
    const others = this.open().filter((socket) => this.deviceOf(socket) !== device);
    if (others.length >= MAX_DEVICES) return new Response("Too many devices", { status: 503 });
    // An older connection of the same device is one it has already lost.
    for (const old of this.ctx.getWebSockets(device)) close(old, REPLACED);
    const { 0: client, 1: server } = new WebSocketPair();
    this.ctx.acceptWebSocket(server, [device]);
    // First, so that it is taken over before anything is said about who is here.
    const kept = this.kept();
    if (kept) {
      server.send(kept);
      await this.postpone();
    }
    server.send(others.length > 0 ? "here" : "gone");
    for (const other of others) other.send("here");
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(socket, message) {
    if (typeof message === "string") {
      // Of the next message. Attached to the socket, as the object may sleep in between.
      if (message === "keep") socket.serializeAttachment({ keep: true });
      return;
    }
    if (message.byteLength > MAX_BYTES) return close(socket, TOO_BIG);
    for (const other of this.open()) if (other !== socket) other.send(message);
    if (!socket.deserializeAttachment()?.keep) return;
    socket.serializeAttachment(null);
    this.keep(message);
    await this.postpone();
    socket.send("stored");
  }

  /** Puts [message] in place of what was kept. */
  keep(message) {
    const sql = this.ctx.storage.sql;
    this.ctx.storage.transactionSync(() => {
      sql.exec("CREATE TABLE IF NOT EXISTS kept (part INTEGER PRIMARY KEY, bytes BLOB)");
      // Written over, so that a state of one part is one written row.
      sql.exec("DELETE FROM kept WHERE part >= ?", Math.ceil(message.byteLength / PART_BYTES));
      for (let part = 0; part * PART_BYTES < message.byteLength; part++) {
        const bytes = message.slice(part * PART_BYTES, (part + 1) * PART_BYTES);
        sql.exec("INSERT OR REPLACE INTO kept VALUES (?, ?)", part, bytes);
      }
    });
  }

  /** What was kept, or null. A room nothing was kept in has no table. */
  kept() {
    const sql = this.ctx.storage.sql;
    if (sql.exec("SELECT 1 FROM sqlite_master WHERE name = 'kept'").toArray().length === 0) return null;
    const parts = sql.exec("SELECT bytes FROM kept ORDER BY part").toArray().map((row) => new Uint8Array(row.bytes));
    if (parts.length === 0) return null;
    const whole = new Uint8Array(parts.reduce((sum, part) => sum + part.length, 0));
    let at = 0;
    for (const part of parts) {
      whole.set(part, at);
      at += part.length;
    }
    return whole;
  }

  /** Moves the forgetting further off, at most once a day: setting an alarm is a written row. */
  async postpone() {
    const later = Date.now() + KEPT_FOR_MS;
    const set = await this.ctx.storage.getAlarm();
    if (set === null || later - set > A_DAY_MS) await this.ctx.storage.setAlarm(later);
  }

  async alarm() {
    if (this.open().length > 0) await this.postpone();
    else await this.ctx.storage.deleteAll();
  }

  webSocketClose(socket) {
    this.leave(socket);
  }

  webSocketError(socket) {
    this.leave(socket);
  }

  /** Tells the last one that it is alone. */
  leave(socket) {
    const left = this.open().filter((other) => other !== socket);
    // The device may have come back on a new connection before the old one ended.
    if (left.length === 1 && this.deviceOf(left[0]) !== this.deviceOf(socket)) left[0].send("gone");
  }

  open() {
    return this.ctx.getWebSockets().filter((socket) => socket.readyState === WebSocket.OPEN);
  }

  deviceOf(socket) {
    return this.ctx.getTags(socket)[0];
  }
}

function close(socket, code) {
  try {
    socket.close(code);
  } catch {
    // Already closed.
  }
}

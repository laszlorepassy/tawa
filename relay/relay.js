// The relay between the devices of one person. It passes their encrypted messages on to each other while they are
// connected, and keeps nothing. shared/.../sync/Relay.kt is its client.
import { DurableObject } from "cloudflare:workers";

const PATH = /^\/room\/([0-9a-f]{64})\/([0-9a-f]{32})$/;
const MAX_BYTES = 4 * 1024 * 1024;
const MAX_DEVICES = 10;
const TOO_BIG = 1009;
const REPLACED = 4000;

export default {
  async fetch(request, env) {
    const found = PATH.exec(new URL(request.url).pathname);
    if (!found) return new Response("Not found", { status: 404 });
    if (request.headers.get("Upgrade") !== "websocket") return new Response("WebSocket only", { status: 426 });
    return env.ROOMS.get(env.ROOMS.idFromName(found[1])).fetch(request);
  },
};

/** The devices that share a code. It sleeps while nothing is said, and the connections stay open: nothing may be kept in its fields. */
export class Room extends DurableObject {
  async fetch(request) {
    const device = PATH.exec(new URL(request.url).pathname)[2];
    const others = this.open().filter((socket) => this.deviceOf(socket) !== device);
    if (others.length >= MAX_DEVICES) return new Response("Too many devices", { status: 503 });
    // An older connection of the same device is one it has already lost.
    for (const old of this.ctx.getWebSockets(device)) close(old, REPLACED);
    const { 0: client, 1: server } = new WebSocketPair();
    this.ctx.acceptWebSocket(server, [device]);
    server.send(others.length > 0 ? "here" : "gone");
    for (const other of others) other.send("here");
    return new Response(null, { status: 101, webSocket: client });
  }

  webSocketMessage(socket, message) {
    if (typeof message === "string") return;
    if (message.byteLength > MAX_BYTES) close(socket, TOO_BIG);
    else for (const other of this.open()) if (other !== socket) other.send(message);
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

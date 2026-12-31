// An in-memory relay with the behaviour of `relay/relay.js`, for the tests (never a real server). Line by line it
// follows the Room class: the kept message first; then "here" (or "gone" when alone) to the newcomer and "here" to
// the others; a second connection of the same device replaces the first (4000); at most 10 other devices (503);
// a binary over 4 MB closes with 1009; "keep" before a binary keeps it and answers "stored"; "gone" goes to the last
// one left, when it is a different device; "keep-alive" is answered without a message.
import type { Bytes } from './../cipher';
import type { RelayHandlers, RelayPeer, RelayTransport } from './../relay';
import { KEEP, KEEP_ALIVE_TEXT } from './../relay';

export const MAX_DEVICES = 10;
const MAX_BYTES = 4 * 1024 * 1024;
const TOO_BIG = 1009;
const REPLACED = 4000;

interface Socket {
  device: string;
  handlers: RelayHandlers;
  closed: boolean;
}

interface Room {
  sockets: Socket[];
  kept: Bytes | null;
}

export class FakeRelay {
  readonly rooms = new Map<string, Room>();
  /** Connections turned away because the room is full. */
  refusals = 0;
  /** While true, every connection is refused: the relay cannot be reached. */
  down = false;
  /** Messages the relay was asked to keep (the sealed state), so far. */
  keeps = 0;

  readonly transport: RelayTransport = async (url, handlers) => {
    if (this.down) throw new Error('The relay cannot be reached');
    const match = /\/room\/([0-9a-f]{64})\/([0-9a-f]{32})$/.exec(url);
    if (!match) throw new Error(`Not a room: ${url}`);
    const roomId = match[1] ?? '';
    const device = match[2] ?? '';
    const room = this.rooms.get(roomId) ?? { sockets: [], kept: null };
    this.rooms.set(roomId, room);
    const others = room.sockets.filter((s) => s.device !== device);
    if (others.length >= MAX_DEVICES) {
      this.refusals++;
      throw new Error('503 Too many devices');
    }
    // An older connection of the same device is one it has already lost.
    for (const old of room.sockets.filter((s) => s.device === device)) old.handlers.closed(REPLACED, '');
    room.sockets = room.sockets.filter((s) => s.device !== device);
    const socket: Socket = { device, handlers, closed: false };
    room.sockets.push(socket);
    const later = (action: () => void) => setTimeout(action, 0);
    if (room.kept) {
      const kept = room.kept;
      later(() => handlers.binary(kept));
    }
    later(() => handlers.text(others.length > 0 ? 'here' : 'gone'));
    for (const other of others) later(() => other.handlers.text('here'));

    let keepNext = false;
    const peer: RelayPeer = {
      sendText: (text) => {
        if (socket.closed) throw new Error('The socket is closed');
        if (text === KEEP) keepNext = true;
        else if (text !== KEEP_ALIVE_TEXT) throw new Error(`Unknown text: ${text}`);
      },
      sendBinary: (bytes) => {
        if (socket.closed) throw new Error('The socket is closed');
        if (bytes.byteLength > MAX_BYTES) {
          peer.close(TOO_BIG, '');
          return;
        }
        for (const other of room.sockets) {
          if (other !== socket) later(() => other.handlers.binary(bytes));
        }
        if (!keepNext) return;
        room.kept = bytes;
        keepNext = false;
        this.keeps++;
        later(() => handlers.text('stored'));
      },
      close: (code, reason) => {
        if (socket.closed) return;
        socket.closed = true;
        room.sockets = room.sockets.filter((s) => s !== socket);
        const left = room.sockets;
        // Tells the last one that it is alone, unless it is the same device on a new connection.
        if (left.length === 1 && left[0]!.device !== device) later(() => left[0]!.handlers.text('gone'));
        later(() => handlers.closed(code, reason));
      },
    };
    return peer;
  };

  /** How many devices are in the room now. */
  peersIn(roomId: string): number {
    return this.rooms.get(roomId)?.sockets.length ?? 0;
  }
}

// Port of Relay.kt: the client of the relay in `relay/relay.js`. A connection to the room of a code, with the device's
// name in the path. The socket is injected (`RelayTransport`), so the tests use a relay in memory. What the relay sends
// is text (here, gone, stored) or binary (the messages of the other devices, sealed); a text "keep" before a binary
// message asks the relay to keep it for those who come later.
import { type Bytes, roomOf } from './cipher';
import { type Timing, Channel, cancelled, isCancelled, withTimeoutOrNull } from './async';
import { type SyncMessage, openMessage, sealMessage } from './message';
import { describeFailure } from './sync-log';

/** The sync relay of the author's app, the one the released web app talks to (its push part is at the same host, under /push/). */
export const RELAY_URL = 'wss://tawa-sync.repassylaszlo.hu';

export const PEER_HERE = 'here';
export const PEER_GONE = 'gone';
export const STORED = 'stored';
/** Before a message the relay is to keep for those that connect later. */
export const KEEP = 'keep';
/** Sent now and then by a browser, which cannot send WebSocket pings; the relay ignores it. */
export const KEEP_ALIVE_TEXT = 'keep-alive';

/** What can happen while a device is connected. */
export type SyncEvent =
  | { type: 'peerHere' }
  | { type: 'peerGone' }
  | { type: 'stored' }
  /** `direct`: it came over a direct channel, not from the relay. */
  | { type: 'received'; sealed: Bytes; direct?: boolean }
  | { type: 'localChange' }
  /** A direct channel to a device opened, or closed. */
  | { type: 'directOpen' }
  | { type: 'directClosed' }
  /** A change sent over a direct channel was not confirmed in time: it goes to the relay now. */
  | { type: 'directLate'; fingerprint: string }
  /** The changes that went directly are due at the relay. */
  | { type: 'storeLater' };

/** The relay could not be reached (`isAtOpening`), or the connection to it broke. The sync waits, and tries again later. */
export class RelayFailure extends Error {
  constructor(
    cause?: unknown,
    readonly isAtOpening = false,
    /** What the log says about it. */
    readonly detail: string = cause === undefined ? '' : describeFailure(cause),
  ) {
    super('The connection to the relay failed');
    this.name = 'RelayFailure';
  }
}

/** Where the relay runs. Blank in a build made without one, which has no sync. */
export interface RelayAddress {
  url: string;
}

/** One open socket to the relay. */
export interface RelayPeer {
  sendText(text: string): void;
  sendBinary(bytes: Bytes): void;
  close(code: number, reason: string): void;
}

/** What a socket reports while it is open. `closed` comes once, when it ends. */
export interface RelayHandlers {
  text(text: string): void;
  binary(bytes: Bytes): void;
  closed(code: number, reason: string): void;
}

/**
 * Opens a socket to [url]; rejects if it cannot be opened. Once [signal] is aborted the socket is not wanted: it is not
 * opened, or if it opens late it is closed at once, and the promise rejects with a cancellation.
 */
export type RelayTransport = (url: string, handlers: RelayHandlers, signal?: AbortSignal) => Promise<RelayPeer>;

/** One connection to the relay. `events` fails with a [RelayFailure] when the connection breaks. */
export class RelayConnection {
  constructor(
    readonly events: Channel<SyncEvent>,
    private readonly peer: RelayPeer,
    private readonly secret: Bytes,
    readonly signal: AbortSignal,
  ) {}

  /** `null` if it is not from one of the devices, or from a version this one does not know. */
  async understand(received: { sealed: Bytes }): Promise<SyncMessage | null> {
    try {
      return await openMessage(this.secret, received.sealed);
    } catch {
      return null;
    }
  }

  /** With [isKept] the relay keeps it too, in place of what it kept before. */
  async send(message: SyncMessage, isKept = false): Promise<void> {
    const sealed = await sealMessage(this.secret, message);
    try {
      if (isKept) this.peer.sendText(KEEP);
      this.peer.sendBinary(sealed);
    } catch (failure) {
      throw new RelayFailure(failure);
    }
  }
}

export class Relay {
  constructor(
    readonly address: RelayAddress,
    private readonly transport: RelayTransport | null,
    private readonly timing: Timing,
  ) {}

  get isSet(): boolean {
    return this.transport !== null && this.address.url.trim() !== '';
  }

  /**
   * Runs [block] on a new connection of [device] to those with [secret], and closes it when that is done. Throws
   * [RelayFailure] if the relay cannot be reached. [signal] ends the connection when it is aborted.
   */
  async connect<T>(
    secret: Bytes,
    device: string,
    block: (connection: RelayConnection) => Promise<T>,
    signal: AbortSignal,
  ): Promise<T> {
    if (!this.transport) throw new RelayFailure(undefined, true, 'No relay');
    const url = `${this.address.url.trim().replace(/\/+$/, '')}/room/${await roomOf(secret)}/${device}`;
    const events = new Channel<SyncEvent>();
    let markClosed: () => void = () => {};
    const closed = new Promise<void>((resolve) => (markClosed = resolve));
    const handlers: RelayHandlers = {
      text: (text) => {
        if (text === PEER_HERE) events.send({ type: 'peerHere' });
        else if (text === PEER_GONE) events.send({ type: 'peerGone' });
        else if (text === STORED) events.send({ type: 'stored' });
      },
      binary: (bytes) => events.send({ type: 'received', sealed: bytes }),
      closed: (code, reason) => {
        events.close(new RelayFailure(undefined, false, `${code} ${reason}`.trim()));
        markClosed();
      },
    };
    let peer: RelayPeer;
    try {
      peer = await this.transport(url, handlers, signal);
    } catch (failure) {
      if (isCancelled(failure)) throw failure;
      throw new RelayFailure(failure, true);
    }
    // A transport that opened after the connection was given up on: it is closed, and nothing is done with it.
    if (signal.aborted) {
      closePeer(peer);
      throw cancelled();
    }
    // A browser cannot send a WebSocket ping: a text message keeps the connection alive instead.
    const keepAlive = setInterval(() => {
      try {
        peer.sendText(KEEP_ALIVE_TEXT);
      } catch {
        clearInterval(keepAlive);
      }
    }, this.timing.keepAlive);
    try {
      return await block(new RelayConnection(events, peer, secret, signal));
    } finally {
      clearInterval(keepAlive);
      // What is still waiting is sent first, and the relay's answer to the closing is waited for a little.
      closePeer(peer);
      await withTimeoutOrNull(this.timing.closeWait, (waitSignal) => untilClosed(closed, waitSignal));
    }
  }
}

/** Closes a socket, which may be closed already: nothing is sent then. */
const closePeer = (peer: RelayPeer): void => {
  try {
    peer.close(1000, '');
  } catch {
    // Already closed: nothing to send.
  }
};

/** Resolves when [closed] does, and is cancelled when [signal] ends first: a wait that gives up must not hold on. */
const untilClosed = (closed: Promise<void>, signal: AbortSignal): Promise<void> =>
  new Promise<void>((resolve, reject) => {
    if (signal.aborted) return reject(cancelled());
    signal.addEventListener('abort', () => reject(cancelled()), { once: true });
    closed.then(resolve);
  });

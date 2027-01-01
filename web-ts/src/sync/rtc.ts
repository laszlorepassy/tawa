// What the direct connection needs of WebRTC, and how a sealed message is cut into frames for a data channel (which takes
// messages of a limited size). The browser's objects are adapted in rtc-browser.ts; the tests use a fake (testing/fake-rtc.ts).

import type { Bytes } from './cipher';

/** A data channel: binary messages in order. */
export interface RtcChannel {
  onopen: (() => void) | null;
  onclose: (() => void) | null;
  onmessage: ((data: Bytes) => void) | null;
  /** Throws if the channel is not open, or the message is too big. */
  send(data: Bytes): void;
  close(): void;
}

/** One connection to a device on the local network. Non-trickle: the description is made once the candidates are in. */
export interface RtcPeer {
  /** For the device that offers: its channel, made before the offer. */
  createChannel(): RtcChannel;
  /** For the device that answers: the channel the other one made. */
  onchannel: ((channel: RtcChannel) => void) | null;
  /** Makes the offer, as the local description. */
  offer(): Promise<void>;
  /** Takes an offer, and makes the answer as the local description. */
  answer(offer: string): Promise<void>;
  /** Takes the answer to this peer's offer. */
  accept(answer: string): Promise<void>;
  /** Resolves when the candidates are all gathered. */
  gathered(): Promise<void>;
  /** The local description, with its candidates, once gathered (empty before). */
  localSdp(): string;
  /** The other side's description, as taken (empty before). */
  remoteSdp(): string;
  /** How far the connection of the candidates got (the browser's iceConnectionState). */
  state(): string;
  /** What became of the connection's test packets, as `checksOf` tells it. */
  checks(): Promise<string>;
  close(): void;
}

/**
 * The addresses a description offers, counted by kind: `ip`, or `name` where the browser hides the address behind a
 * `.local` name, which the other device has to be able to look up. No address is told.
 */
export const candidatesOf = (sdp: string): string => {
  let ip = 0;
  let name = 0;
  for (const line of sdp.split(/\r?\n/)) {
    if (!line.startsWith('a=candidate:')) continue;
    if (line.split(' ')[4]?.endsWith('.local')) name++;
    else ip++;
  }
  return ip + name === 0 ? 'none' : `${ip} ip, ${name} name`;
};

/** One entry of the browser's connection statistics; only the candidate pairs and their candidates are read. */
export interface RtcStat {
  type: string;
  id?: string;
  requestsSent?: number;
  responsesReceived?: number;
  requestsReceived?: number;
  localCandidateId?: string;
  remoteCandidateId?: string;
  protocol?: string;
  address?: string;
}

/** The kind of an address, without telling the address. */
const kindOf = (address: string | undefined): string => {
  if (!address) return '?';
  if (address.endsWith('.local')) return 'name';
  return address.includes(':') ? 'v6' : 'v4';
};

/**
 * The test packets of the candidate pairs: how many this device sent, how many of those were answered, and how many
 * came from the other one, in all and by the protocol and the kind of the other one's address (as sent/answered/received).
 * None received on both devices: the network does not let them through.
 */
export const checksOf = (stats: Iterable<RtcStat>): string => {
  const all = [...stats];
  const candidates = new Map(all.filter((stat) => stat.type.endsWith('-candidate')).map((stat) => [stat.id, stat]));
  const total = [0, 0, 0];
  const kinds = new Map<string, number[]>();
  for (const pair of all) {
    if (pair.type !== 'candidate-pair') continue;
    const remote = candidates.get(pair.remoteCandidateId);
    const kind = `${remote?.protocol ?? '?'} ${kindOf(remote?.address)}`;
    const counts = [pair.requestsSent ?? 0, pair.responsesReceived ?? 0, pair.requestsReceived ?? 0];
    const sum = kinds.get(kind) ?? [0, 0, 0];
    counts.forEach((n, i) => {
      sum[i] = (sum[i] ?? 0) + n;
      total[i] = (total[i] ?? 0) + n;
    });
    kinds.set(kind, sum);
  }
  const byKind = [...kinds].map(([kind, sum]) => `${kind} ${sum.join('/')}`).join(', ');
  return `sent ${total[0]}, answered ${total[1]}, received ${total[2]}${byKind && ` [${byKind}]`}`;
};

/** Makes a connection. Throws if WebRTC cannot be used here. */
export type RtcFactory = () => RtcPeer;

/** A frame is at most this big: the smallest message size a browser takes on every data channel. */
export const FRAME_BYTES = 16 * 1024;
const HEADER_BYTES = 12;
const PAYLOAD_BYTES = FRAME_BYTES - HEADER_BYTES;
/** A message is at most this many frames (64 MB). */
const MAX_FRAMES = 4096;
/** Messages that are still being put together at once: an older one is given up. */
const MAX_PENDING = 8;

/** A random number that names a message among those on a channel. */
export const newMessageId = (): number => crypto.getRandomValues(new Uint32Array(1))[0] ?? 0;

/** Cuts [sealed] into frames: each has the message id, its index and the count, then its part. */
export const framesOf = (sealed: Bytes, id: number): Bytes[] => {
  const count = Math.max(1, Math.ceil(sealed.length / PAYLOAD_BYTES));
  if (count > MAX_FRAMES) throw new Error('The message is too big for a direct connection');
  const frames: Bytes[] = [];
  for (let index = 0; index < count; index++) {
    const part = sealed.subarray(index * PAYLOAD_BYTES, (index + 1) * PAYLOAD_BYTES);
    const frame = new Uint8Array(HEADER_BYTES + part.length);
    const view = new DataView(frame.buffer);
    view.setUint32(0, id);
    view.setUint32(4, index);
    view.setUint32(8, count);
    frame.set(part, HEADER_BYTES);
    frames.push(frame);
  }
  return frames;
};

interface Pending {
  count: number;
  parts: (Bytes | undefined)[];
  received: number;
}

/** Puts the frames of each message back together. Throws if a frame does not fit the ones before it. */
export class Reassembler {
  private readonly pending = new Map<number, Pending>();

  /** The whole message, once its last frame came; otherwise `null`. */
  push(frame: Bytes): Bytes | null {
    if (frame.length < HEADER_BYTES) throw new Error('A frame is too short');
    const view = new DataView(frame.buffer, frame.byteOffset, frame.byteLength);
    const id = view.getUint32(0);
    const index = view.getUint32(4);
    const count = view.getUint32(8);
    if (count < 1 || count > MAX_FRAMES || index >= count) throw new Error('A frame is out of range');
    let message = this.pending.get(id);
    if (!message) {
      if (this.pending.size >= MAX_PENDING) this.pending.delete(this.pending.keys().next().value as number);
      message = { count, parts: new Array<Bytes | undefined>(count), received: 0 };
      this.pending.set(id, message);
    }
    if (message.count !== count) throw new Error('A frame does not fit its message');
    if (message.parts[index] === undefined) {
      message.parts[index] = frame.slice(HEADER_BYTES);
      message.received++;
    }
    if (message.received < count) return null;
    this.pending.delete(id);
    const size = message.parts.reduce((sum, part) => sum + (part?.length ?? 0), 0);
    const whole = new Uint8Array(size);
    let at = 0;
    for (const part of message.parts) {
      whole.set(part!, at);
      at += part!.length;
    }
    return whole;
  }
}

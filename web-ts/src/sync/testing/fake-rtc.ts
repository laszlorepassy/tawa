// An in-memory WebRTC for the tests: the peers of one network find each other by the description they exchange, and
// their data channels pass the messages on in a moment, as a browser's would. It takes messages of at most `maxBytes`,
// as a data channel does, so that the framing is tested. Nothing leaves the test.
import type { RtcChannel, RtcFactory, RtcPeer } from '../rtc';

export interface FakeRtcOptions {
  /** The channels never open: the direct connection fails. */
  neverOpens?: boolean;
  /** After this long a connection has forgotten its test packets, as a browser does with the failed pairs. */
  forgetsAfter?: number;
  /** The largest message a channel takes. */
  maxBytes?: number;
}

/** The peers of one test network. `factory` is what a device is given in place of the browser's WebRTC. */
export class FakeRtcNetwork {
  private readonly peers = new Map<string, FakePeer>();
  private serial = 0;
  /** While true, a connection cannot be made at all (WebRTC is blocked). */
  blocked = false;
  /** Channels that opened, so far. */
  opened = 0;
  neverOpens: boolean;
  readonly maxBytes: number;
  readonly forgetsAfter: number;

  constructor(options: FakeRtcOptions = {}) {
    this.neverOpens = options.neverOpens ?? false;
    this.maxBytes = options.maxBytes ?? 16 * 1024;
    this.forgetsAfter = options.forgetsAfter ?? Infinity;
  }

  readonly factory: RtcFactory = () => {
    if (this.blocked) throw new Error('WebRTC is blocked on this network');
    const peer = new FakePeer(this, `peer${++this.serial}`);
    this.peers.set(peer.id, peer);
    return peer;
  };

  /** The peer with the id of a description (`offer:<id>`), or `undefined`. */
  find(description: string): FakePeer | undefined {
    const id = description.split(':')[1] ?? '';
    return this.peers.get(id);
  }
}

class FakePeer implements RtcPeer {
  onchannel: ((channel: RtcChannel) => void) | null = null;
  private offering: FakeChannel | null = null;
  private description = '';
  private closed = false;
  private readonly made = Date.now();

  constructor(
    private readonly network: FakeRtcNetwork,
    readonly id: string,
  ) {}

  createChannel(): RtcChannel {
    this.offering = new FakeChannel(this.network);
    return this.offering;
  }

  async offer(): Promise<void> {
    this.description = `offer:${this.id}`;
  }

  async answer(offer: string): Promise<void> {
    const other = this.network.find(offer);
    if (!other?.offering) throw new Error('No offer to answer');
    const mine = new FakeChannel(this.network);
    FakeChannel.pair(other.offering, mine);
    this.description = `answer:${this.id}`;
    this.onchannel?.(mine);
  }

  async accept(answer: string): Promise<void> {
    if (!this.network.find(answer)) throw new Error('No answer to accept');
  }

  gathered(): Promise<void> {
    return Promise.resolve();
  }

  localSdp(): string {
    return this.description;
  }

  remoteSdp(): string {
    return '';
  }

  state(): string {
    return 'new';
  }

  async checks(): Promise<string> {
    const sent = Date.now() - this.made < this.network.forgetsAfter ? 9 : 0;
    return `sent ${sent}, answered 0, received 0`;
  }

  close(): void {
    if (this.closed) return;
    this.closed = true;
    this.offering?.close();
  }
}

class FakeChannel implements RtcChannel {
  onopen: (() => void) | null = null;
  onclose: (() => void) | null = null;
  onmessage: ((data: Uint8Array<ArrayBuffer>) => void) | null = null;
  private partner: FakeChannel | null = null;
  private isOpen = false;
  private isClosed = false;

  constructor(private readonly network: FakeRtcNetwork) {}

  static pair(a: FakeChannel, b: FakeChannel): void {
    a.partner = b;
    b.partner = a;
    if (a.network.neverOpens) return;
    setTimeout(() => {
      for (const channel of [a, b]) {
        channel.isOpen = true;
        channel.network.opened++;
        channel.onopen?.();
      }
    }, 0);
  }

  send(data: Uint8Array<ArrayBuffer>): void {
    if (!this.isOpen || this.isClosed || !this.partner) throw new Error('The channel is not open');
    if (data.byteLength > this.network.maxBytes) throw new Error('The message is too big for the channel');
    const copy = new Uint8Array(data.slice());
    const partner = this.partner;
    setTimeout(() => partner.onmessage?.(copy), 0);
  }

  close(): void {
    if (this.isClosed) return;
    this.isClosed = true;
    const partner = this.partner;
    setTimeout(() => {
      this.onclose?.();
      if (partner && !partner.isClosed) partner.close();
    }, 0);
  }
}

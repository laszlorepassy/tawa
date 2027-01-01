// The direct channels of one connection to the relay: a WebRTC data channel to each device of the code that can be
// reached on this network. The offers and answers go through the relay as sealed `rtc` messages that are not kept; the
// data goes over the channel, sealed like the relay's messages, in frames. The lower device name offers, so two devices
// never offer to each other. A channel that does not open in time is given up, and the server is used as before.
import type { Bytes } from './cipher';
import { withTimeoutOrNull, type Timing } from './async';
import { type RtcMessage, type SyncMessage, sealMessage } from './message';
import type { RelayConnection } from './relay';
import { type SyncLog, describeFailure } from './sync-log';
import { type RtcChannel, type RtcFactory, type RtcPeer, Reassembler, candidatesOf, framesOf, newMessageId } from './rtc';

/** What the conversation needs of the direct channels. */
export interface DirectSender {
  /** Whether a channel to a device is open now. */
  isOpen(): boolean;
  /** Sends [message] over every open channel. Throws if none is open. */
  send(message: SyncMessage): Promise<void>;
  /** Tells the devices of the room that this one can connect directly. */
  announce(): void;
  /** Takes a `rtc` message that came through the relay. */
  onRelay(message: RtcMessage): Promise<void>;
}

export interface DirectDeps {
  rtc: RtcFactory;
  device: string;
  secret: Bytes;
  /** The connection to the relay: the signals go through it, and the events of the channels come into its events. */
  opened: RelayConnection;
  timing: Timing;
  log: SyncLog;
}

interface Link {
  name: string;
  peer: RtcPeer;
  /** The offer this connection belongs to, and whether it was made here. */
  attempt?: string;
  offered: boolean;
  channel: RtcChannel | null;
  isOpen: boolean;
  /** Given up or closed: nothing more is done with it. */
  isGone: boolean;
  timer?: ReturnType<typeof setTimeout>;
  probe?: ReturnType<typeof setTimeout>;
  /** The test packets as they were halfway: the browser forgets the pairs that failed, and their counts with them. */
  checks?: Promise<string>;
  reassembler: Reassembler;
}

/** A channel that did not open is offered this many more times. */
const RETRIES = 2;

const newAttempt = (): string => newMessageId().toString(36);

export class DirectLinks implements DirectSender {
  private readonly links = new Map<string, Link>();
  private isClosed = false;
  /** Tells the others whether this is the connection they already know. */
  private readonly instance = newAttempt();
  /** For each device offered to: the connection of it that was announced, and how often it was offered again. */
  private readonly known = new Map<string, string | undefined>();
  private readonly retried = new Map<string, number>();
  private readonly retryTimers = new Map<string, ReturnType<typeof setTimeout>>();

  constructor(private readonly d: DirectDeps) {}

  isOpen(): boolean {
    for (const link of this.links.values()) if (link.isOpen) return true;
    return false;
  }

  announce(): void {
    this.signal({ type: 'rtc', from: this.d.device, kind: 'ready', attempt: this.instance }).catch(() => {
      // The relay connection is gone: the conversation ends by itself.
    });
  }

  async onRelay(message: RtcMessage): Promise<void> {
    if (this.isClosed || message.from === this.d.device) return;
    switch (message.kind) {
      case 'ready': {
        if (this.d.device >= message.from) return;
        // A device that has connected anew has forgotten the old attempt: it is given up for a new one.
        const isNew = message.attempt !== undefined && this.known.get(message.from) !== message.attempt;
        const old = this.links.get(message.from);
        if (old && !isNew) return;
        if (isNew) {
          this.known.set(message.from, message.attempt);
          this.forgetRetries(message.from);
        }
        if (old) this.dropLink(old);
        await this.offer(message.from);
        return;
      }
      case 'offer':
        // Only the lower name offers: an offer from the higher one is not taken.
        if (message.to !== this.d.device || message.from > this.d.device || message.sdp === undefined) return;
        await this.answer(message.from, message.sdp, message.attempt);
        return;
      case 'answer': {
        const link = this.links.get(message.from);
        if (message.to !== this.d.device || message.sdp === undefined || !link || link.isOpen) return;
        // The answer to an offer that has been replaced meanwhile.
        if (message.attempt !== undefined && message.attempt !== link.attempt) return;
        try {
          await link.peer.accept(message.sdp);
        } catch (failure) {
          this.failLink(link, failure);
        }
        return;
      }
    }
  }

  /** Sealed, cut into frames, and sent over every open channel. */
  async send(message: SyncMessage): Promise<void> {
    const sealed = await sealMessage(this.d.secret, message);
    const open = [...this.links.values()].filter((link) => link.isOpen && link.channel !== null);
    if (open.length === 0) throw new Error('No direct channel is open');
    const frames = framesOf(sealed, newMessageId());
    for (const link of open) for (const frame of frames) link.channel?.send(frame);
  }

  /** Closes every channel. What was sent over them is not waited for. */
  close(): void {
    this.isClosed = true;
    for (const name of [...this.retryTimers.keys()]) this.forgetRetries(name);
    for (const link of [...this.links.values()]) this.dropLink(link);
  }

  private async offer(name: string): Promise<void> {
    let link: Link | undefined;
    try {
      const peer = this.d.rtc();
      link = this.newLink(name, peer);
      link.offered = true;
      link.attempt = newAttempt();
      this.wire(link, peer.createChannel());
      await peer.offer();
      await withTimeoutOrNull(this.d.timing.iceLimit, () => peer.gathered());
      await this.signal({ type: 'rtc', from: this.d.device, kind: 'offer', to: name, sdp: peer.localSdp(), attempt: link.attempt });
    } catch (failure) {
      if (link) this.failLink(link, failure);
      else this.d.log.add('DIRECT_FAILED', describeFailure(failure));
    }
  }

  private async answer(name: string, offer: string, attempt?: string): Promise<void> {
    let link: Link | undefined;
    try {
      // A new offer replaces the connection the device had.
      const old = this.links.get(name);
      if (old) this.dropLink(old);
      const peer = this.d.rtc();
      const made = this.newLink(name, peer);
      link = made;
      made.attempt = attempt;
      peer.onchannel = (channel) => {
        if (!made.isGone && made.channel === null) this.wire(made, channel);
      };
      await peer.answer(offer);
      await withTimeoutOrNull(this.d.timing.iceLimit, () => peer.gathered());
      await this.signal({ type: 'rtc', from: this.d.device, kind: 'answer', to: name, sdp: peer.localSdp(), attempt });
    } catch (failure) {
      if (link) this.failLink(link, failure);
      else this.d.log.add('DIRECT_FAILED', describeFailure(failure));
    }
  }

  private newLink(name: string, peer: RtcPeer): Link {
    const link: Link = { name, peer, offered: false, channel: null, isOpen: false, isGone: false, reassembler: new Reassembler() };
    this.links.set(name, link);
    link.timer = setTimeout(() => this.failLink(link, new Error('The direct channel did not open in time')), this.d.timing.openLimit);
    link.probe = setTimeout(() => (link.checks = this.checksNow(link)), this.d.timing.openLimit / 2);
    return link;
  }

  private checksNow(link: Link): Promise<string> {
    return link.peer.checks().catch(() => 'unknown');
  }

  private wire(link: Link, channel: RtcChannel): void {
    link.channel = channel;
    channel.onopen = () => {
      if (link.isGone) return;
      clearTimeout(link.timer);
      clearTimeout(link.probe);
      link.isOpen = true;
      this.forgetRetries(link.name);
      this.d.log.add('DIRECT_OPEN');
      this.d.opened.events.send({ type: 'directOpen' });
    };
    channel.onmessage = (data) => {
      if (link.isGone) return;
      try {
        const sealed = link.reassembler.push(data);
        if (sealed) this.d.opened.events.send({ type: 'received', sealed, direct: true });
      } catch (failure) {
        this.failLink(link, failure);
      }
    };
    channel.onclose = () => {
      if (link.isGone) return;
      if (!link.isOpen) this.failLink(link, new Error('The direct channel closed before it opened'));
      else this.dropLink(link);
    };
  }

  /** A connection that did not work: it is logged, and the server is used. */
  private failLink(link: Link, failure: unknown): void {
    if (link.isGone) return;
    if (link.isOpen) {
      this.d.log.add('DIRECT_FAILED', describeFailure(failure));
      this.dropLink(link);
      return;
    }
    // A channel that never opened says where it stopped, what each side offered to be reached at, and what became of
    // the test packets. The connection is closed only once it has told those.
    const where = `ice: ${link.peer.state()}; this device: ${candidatesOf(link.peer.localSdp())}; other: ${candidatesOf(link.peer.remoteSdp())}`;
    const checks = link.checks ?? this.checksNow(link);
    this.dropLink(link, checks);
    if (link.offered) this.offerAgain(link.name);
    void checks.then((told) => this.d.log.add('DIRECT_FAILED', `${describeFailure(failure)} (${where}; checks: ${told})`));
  }

  private offerAgain(name: string): void {
    const done = this.retried.get(name) ?? 0;
    if (this.isClosed || done >= RETRIES) return;
    this.retried.set(name, done + 1);
    this.retryTimers.set(
      name,
      setTimeout(() => {
        if (!this.links.has(name)) void this.offer(name);
      }, this.d.timing.retryDirect),
    );
  }

  private forgetRetries(name: string): void {
    clearTimeout(this.retryTimers.get(name));
    this.retryTimers.delete(name);
    this.retried.delete(name);
  }

  /** Closes the link. An open one is told to the conversation, which then sends by the server again. */
  private dropLink(link: Link, before?: Promise<unknown>): void {
    if (link.isGone) return;
    link.isGone = true;
    clearTimeout(link.timer);
    clearTimeout(link.probe);
    if (this.links.get(link.name) === link) this.links.delete(link.name);
    const wasOpen = link.isOpen;
    link.isOpen = false;
    try {
      link.channel?.close();
    } catch {
      // Already closed.
    }
    const closePeer = () => {
      try {
        link.peer.close();
      } catch {
        // Already closed.
      }
    };
    if (before) void before.then(closePeer);
    else closePeer();
    if (wasOpen) this.d.opened.events.send({ type: 'directClosed' });
  }

  private async signal(message: SyncMessage): Promise<void> {
    if (this.isClosed) return;
    await this.d.opened.send(message, false);
  }
}

// Port of Conversation.kt: what is said over one connection by this device: who is here, the state each side has, and
// the messages that take it over. `join` is called when another device invites this one to its code.
// With direct channels (direct.ts) the same messages go over them when one is open: a change sent that way is
// confirmed by the other device's hello, and the relay copy is written later, once, instead of at once.
import { type Timing, isCancelled, withTimeoutOrNull } from './async';
import { type RelayConnection, RelayFailure, type SyncEvent } from './relay';
import { type SyncMessage, SYNC_VERSION, fingerprint, toState, type StateMessage } from './message';
import { type SyncState } from './items';
import type { SyncTables } from './sync-tables';
import type { PairingStore } from './pairing-store';
import type { SyncLog } from './sync-log';
import { describeFailure, describeWithPlace } from './sync-log';
import { sameState } from './sync-tables';
import type { SyncStatus } from './sync-types';
import { parseCode } from './cipher';
import type { DirectSender } from './direct';

/** The versions of the app this one can take over: the oldest, and this one. */
export const OLDEST_READABLE_VERSION = 2;

export interface ConversationDeps {
  opened: RelayConnection;
  device: string;
  tables: SyncTables;
  pairings: PairingStore;
  status(): SyncStatus;
  setStatus(status: SyncStatus): void;
  log: SyncLog;
  join(code: string): Promise<void>;
  timing: Timing;
  /** The direct channels of this connection: `null` or absent when it makes none. */
  direct?: DirectSender | null;
}

/** Differs from [other], which may be missing. */
const differs = (state: SyncState, other: SyncState | null): boolean => other === null || !sameState(state, other);

/** A change sent over a direct channel, which the other device has not confirmed (with its hello) yet. */
interface Pending {
  fingerprint: string;
}

export class Conversation {
  private isPeerHere = false;
  private isSettled = false;
  /** The relay has said who is here, and what it kept, if anything, came before that. */
  isJoined = false;
  private isStoring = false;
  /** A newer or older app has written what the relay keeps, or is here: it is not written over. */
  hasOtherVersion = false;
  /** What this device said last since somebody arrived. */
  private told: SyncState | null = null;
  /** What this device and those it heard of, or the relay, have in common. */
  agreed: SyncState | null = null;
  private pending: Pending | null = null;
  private lateTimer: ReturnType<typeof setTimeout> | undefined;
  private laterTimer: ReturnType<typeof setTimeout> | undefined;

  constructor(private readonly d: ConversationDeps) {}

  /** For a code that is shown: until a device that took it has what is here. */
  async followUntilPaired(): Promise<void> {
    while (!this.isSettled || this.d.pairings.get()?.isConfirmed !== true) {
      await this.handle(await this.d.opened.events.receive(this.d.opened.signal));
    }
    await this.receiveWithin(this.d.timing.answerWait, () => !this.isStoring);
  }

  /** Takes what the relay kept, leaves there what is new here, and hears out a device that is there now. */
  async exchangeOnce(): Promise<void> {
    // What the relay kept comes first: it is taken over before anything is sent, or it would be written over.
    await this.receiveWithin(this.d.timing.peerWait, () => this.isJoined);
    if (this.isPeerHere) await this.receiveWithin(this.d.timing.answerWait, () => this.isSettled || !this.isPeerHere);
    // Until the relay has said who is here, what it kept is not known yet: telling now would write over it.
    if (this.isJoined) await this.tellNews();
    await this.receiveWithin(this.d.timing.answerWait, () => !this.isStoring);
  }

  /**
   * Stays on the connection for [ms], and handles what comes as it comes. It ends with a cancellation when the
   * connection is given up, and quietly when the time is up.
   */
  async stayFor(ms: number): Promise<void> {
    await withTimeoutOrNull(
      ms,
      async (signal): Promise<void> => {
        for (;;) await this.process(await this.d.opened.events.receive(signal));
      },
      this.d.opened.signal,
    );
  }

  /**
   * Writes what the changes sent directly have left out, when this device is not connected to the relay: the first
   * exchange of a connection does it, as the relay kept nothing new since.
   */
  async storeIfBehind(): Promise<void> {
    if (!this.isJoined || this.hasOtherVersion || this.pending !== null || !this.d.pairings.isRelayBehind()) return;
    if (this.d.pairings.get()?.isConfirmed !== true) return;
    await this.tellRelay(await this.d.tables.read(this.d.device));
    await this.receiveWithin(this.d.timing.answerWait, () => !this.isStoring);
  }

  /** Ends what is waiting for the connection: a change that was sent directly is not confirmed any more. */
  close(): void {
    this.clearPending();
    clearTimeout(this.laterTimer);
    this.laterTimer = undefined;
  }

  private async receiveWithin(limit: number, isDone: () => boolean): Promise<void> {
    await withTimeoutOrNull(
      limit,
      async (signal) => {
        while (!isDone()) await this.process(await this.d.opened.events.receive(signal));
      },
      this.d.opened.signal,
    );
  }

  /** One event. A failure of this device (a database, say) is logged and the sync goes on; of the connection, it ends it. */
  private async process(event: SyncEvent): Promise<void> {
    try {
      await this.handle(event);
    } catch (failure) {
      if (isCancelled(failure) || failure instanceof RelayFailure) throw failure;
      this.d.log.add('FAILED', describeWithPlace(failure));
    }
  }

  private async handle(event: SyncEvent): Promise<void> {
    switch (event.type) {
      case 'peerHere':
        return this.greet();
      case 'peerGone':
        this.isPeerHere = false;
        this.isJoined = true;
        if (!this.hasOtherVersion) this.d.setStatus('WAITING');
        this.d.log.add('PEER_GONE');
        return this.tellNews();
      // Not before what the relay kept is taken over, or it would be lost under this.
      case 'localChange':
        if (this.isJoined) await this.tellNews();
        return;
      case 'stored':
        if (this.pending === null) this.isStoring = false;
        this.d.log.add('STORED');
        return;
      case 'received': {
        const message = await this.d.opened.understand(event);
        if (message === null) this.d.log.add('UNREADABLE');
        else await this.answer(message, event.direct === true);
        return;
      }
      case 'directOpen':
        return this.helloDirect(true);
      case 'directClosed':
        if (this.pending !== null && !this.d.direct?.isOpen()) await this.fallBack('The direct channel closed');
        return;
      case 'directLate':
        if (this.pending?.fingerprint === event.fingerprint) await this.fallBack('The change was not confirmed in time');
        return;
      case 'storeLater':
        return this.storeLater();
      default:
        return;
    }
  }

  /** Everyone does this when one arrives, so the new one hears of all and they of it. */
  private async greet(): Promise<void> {
    this.isPeerHere = true;
    this.isJoined = true;
    this.isSettled = false;
    this.told = null;
    this.d.log.add('PEER_HERE');
    if (this.d.status() !== 'CONNECTED') this.d.setStatus('WAITING');
    const state = await this.d.tables.read(this.d.device);
    await this.d.opened.send({ type: 'hello', version: SYNC_VERSION, fingerprint: await fingerprint(state) });
    this.d.direct?.announce();
    // The relay has nothing yet.
    if (this.agreed === null) await this.tellNews();
  }

  /** The hello over the direct channels: the other device answers with what it has, if it differs. */
  private async helloDirect(isNew: boolean): Promise<void> {
    const direct = this.d.direct;
    if (!direct?.isOpen()) return;
    if (isNew) this.told = null;
    const state = await this.d.tables.read(this.d.device);
    await direct.send({ type: 'hello', version: SYNC_VERSION, fingerprint: await fingerprint(state) }).catch(() => {
      // The channel closed meanwhile: its closing is an event of its own.
    });
  }

  /**
   * Sends what the others, or the relay, do not have yet. A device whose code nobody has taken says nothing: what it
   * would find at the relay later has to be from another one.
   */
  private async tellNews(): Promise<void> {
    if (this.hasOtherVersion || this.d.pairings.get()?.isConfirmed !== true) return;
    const state = await this.d.tables.read(this.d.device);
    if (differs(state, this.agreed)) await this.tell(state);
  }

  private async answer(message: SyncMessage, viaDirect: boolean): Promise<void> {
    switch (message.type) {
      case 'hello':
        return this.hear(message, viaDirect);
      case 'state':
        if (message.version >= OLDEST_READABLE_VERSION && message.version <= SYNC_VERSION) {
          await this.takeOver(message);
          // What came over a channel is confirmed to the sender by a hello over the same channel.
          if (viaDirect) await this.helloDirect(false);
          return;
        }
        return this.otherVersion();
      case 'invite': {
        const isFree = this.d.pairings.get()?.isConfirmed === false;
        if (isFree && parseCode(message.code) !== null) await this.d.join(message.code);
        return;
      }
      case 'rtc':
        // Only the relay carries the signals of a connection; a channel's own messages are not taken for them.
        if (!viaDirect) await this.d.direct?.onRelay(message);
        return;
    }
  }

  /** It has the secret, so it got the code from here. */
  private confirm(): void {
    const pairing = this.d.pairings.get();
    if (pairing && !pairing.isConfirmed) this.d.pairings.save({ ...pairing, isConfirmed: true });
  }

  private otherVersion(): void {
    this.hasOtherVersion = true;
    this.d.setStatus('OTHER_VERSION');
    this.d.log.add('OTHER_VERSION');
  }

  private async hear(hello: { version: number; fingerprint: string }, viaDirect: boolean): Promise<void> {
    this.confirm();
    if (hello.version !== SYNC_VERSION) {
      this.otherVersion();
      return;
    }
    const state = await this.d.tables.read(this.d.device);
    const sum = await fingerprint(state);
    if (sum === hello.fingerprint) {
      this.agreed = state;
      // The other device has what was sent over the channel: it is delivered.
      if (viaDirect && this.pending?.fingerprint === sum) this.delivered();
      this.settled();
    } else if (differs(state, this.told)) {
      await this.tell(state);
    }
  }

  private async takeOver(message: StateMessage): Promise<void> {
    let theirs: SyncState;
    try {
      theirs = toState(message);
    } catch (failure) {
      this.d.log.add('UNREADABLE', describeFailure(failure));
      return;
    }
    this.confirm();
    const merged = await this.d.tables.receive(theirs, this.d.device);
    // The others heard it too, and come to the same by themselves if they know what this device said.
    // What an older version left there is replaced, but never what a newer one did.
    const isNews = differs(merged, theirs) || message.version < SYNC_VERSION;
    if (isNews && differs(merged, this.told) && !this.hasOtherVersion) await this.tell(merged);
    this.agreed = merged;
    this.settled();
  }

  private settled(): void {
    this.isSettled = true;
    this.d.setStatus(this.isPeerHere ? 'CONNECTED' : 'WAITING');
    this.d.log.add('IN_SYNC');
  }

  /** The changes that went directly are written at the relay, once, when they have been quiet for a while. */
  private async storeLater(): Promise<void> {
    if (this.pending !== null || !this.isJoined || this.hasOtherVersion || !this.d.pairings.isRelayBehind()) return;
    if (this.d.pairings.get()?.isConfirmed !== true) return;
    await this.tellRelay(await this.d.tables.read(this.d.device));
  }

  private async tell(state: SyncState): Promise<void> {
    if (this.d.direct?.isOpen() && (await this.tellDirect(state))) return;
    await this.tellRelay(state);
  }

  /** Sent over the open channels. Until the other device confirms it with its hello, it is pending. */
  private async tellDirect(state: SyncState): Promise<boolean> {
    const direct = this.d.direct;
    if (!direct) return false;
    const sum = await fingerprint(state);
    this.clearPending();
    this.pending = { fingerprint: sum };
    this.isStoring = true;
    this.told = state;
    this.agreed = state;
    this.lateTimer = setTimeout(
      () => this.d.opened.events.send({ type: 'directLate', fingerprint: sum }),
      this.d.timing.directLimit,
    );
    try {
      await direct.send({ type: 'state', version: SYNC_VERSION, items: [...state.values()] });
      return true;
    } catch {
      // The channel went away as it was sent: the relay takes it.
      this.clearPending();
      return false;
    }
  }

  /** Sent to the relay, to be kept there for those who connect later. */
  private async tellRelay(state: SyncState): Promise<void> {
    this.clearPending();
    await this.d.opened.send({ type: 'state', version: SYNC_VERSION, items: [...state.values()] }, true);
    this.isStoring = true;
    this.told = state;
    this.agreed = state;
    this.d.pairings.setRelayBehind(false);
  }

  /** The other device did not confirm the change over the channel in time: it goes to the relay at once. */
  private async fallBack(reason: string): Promise<void> {
    this.clearPending();
    this.d.log.add('DIRECT_FAILED', reason);
    if (this.hasOtherVersion) return;
    await this.tellRelay(await this.d.tables.read(this.d.device));
  }

  /** The other device has what was sent directly: the relay copy is due later, once. */
  private delivered(): void {
    this.clearPending();
    this.isStoring = false;
    this.d.log.add('DIRECT');
    this.d.pairings.setRelayBehind(true);
    clearTimeout(this.laterTimer);
    this.laterTimer = setTimeout(() => this.d.opened.events.send({ type: 'storeLater' }), this.d.timing.relayLater);
  }

  private clearPending(): void {
    this.pending = null;
    clearTimeout(this.lateTimer);
    this.lateTimer = undefined;
  }
}

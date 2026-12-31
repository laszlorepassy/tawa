// Port of Conversation.kt: what is said over one connection by this device: who is here, the state each side has, and
// the messages that take it over. `join` is called when another device invites this one to its code.
import { type Timing, withTimeoutOrNull } from './async';
import { type RelayConnection, type SyncEvent } from './relay';
import { type SyncMessage, SYNC_VERSION, fingerprint, toState, type StateMessage } from './message';
import { type SyncState } from './items';
import type { SyncTables } from './sync-tables';
import type { PairingStore } from './pairing-store';
import type { SyncLog } from './sync-log';
import { describeFailure } from './sync-log';
import { sameState } from './sync-tables';
import type { SyncStatus } from './sync-types';
import { parseCode } from './cipher';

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
}

/** Differs from [other], which may be missing. */
const differs = (state: SyncState, other: SyncState | null): boolean => other === null || !sameState(state, other);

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

  private async receiveWithin(limit: number, isDone: () => boolean): Promise<void> {
    await withTimeoutOrNull(
      limit,
      async (signal) => {
        while (!isDone()) await this.handle(await this.d.opened.events.receive(signal));
      },
      this.d.opened.signal,
    );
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
        this.isStoring = false;
        this.d.log.add('STORED');
        return;
      case 'received': {
        const message = await this.d.opened.understand(event);
        if (message === null) this.d.log.add('UNREADABLE');
        else await this.answer(message);
        return;
      }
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
    // The relay has nothing yet.
    if (this.agreed === null) await this.tellNews();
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

  private async answer(message: SyncMessage): Promise<void> {
    switch (message.type) {
      case 'hello':
        return this.hear(message);
      case 'state':
        if (message.version >= OLDEST_READABLE_VERSION && message.version <= SYNC_VERSION) return this.takeOver(message);
        return this.otherVersion();
      case 'invite': {
        const isFree = this.d.pairings.get()?.isConfirmed === false;
        if (isFree && parseCode(message.code) !== null) await this.d.join(message.code);
        return;
      }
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

  private async hear(hello: { version: number; fingerprint: string }): Promise<void> {
    this.confirm();
    if (hello.version !== SYNC_VERSION) {
      this.otherVersion();
      return;
    }
    const state = await this.d.tables.read(this.d.device);
    if ((await fingerprint(state)) === hello.fingerprint) {
      this.agreed = state;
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

  private async tell(state: SyncState): Promise<void> {
    await this.d.opened.send({ type: 'state', version: SYNC_VERSION, items: [...state.values()] }, true);
    this.isStoring = true;
    this.told = state;
    this.agreed = state;
  }
}

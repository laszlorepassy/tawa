// Port of Sync.kt: keeps the records of any number of devices the same. The relay keeps the last state sent, encrypted:
// a device leaves there what is new here, and now and then takes what the others left. While the page is shown and a
// code is kept, the connection to the relay stays open, so that the devices meet; devices that can reach each other on
// this network send their changes over a direct channel (direct.ts), and the relay is written once, later.
import { type Bytes, codeOf, newSecret, parseCode } from './cipher';
import { Channel, Mutex, type Timing, cancelled, isCancelled, linkedSignal, sleep, withTimeoutOrNull } from './async';
import { Conversation } from './conversation';
import { DirectLinks } from './direct';
import type { SyncState } from './items';
import { invite } from './invitation';
import { type Pairing, PairingStore, newDeviceName } from './pairing-store';
import type { RtcFactory } from './rtc';
import { type Relay, RelayConnection, RelayFailure } from './relay';
import { type SyncLog, describeWithPlace } from './sync-log';
import { type JoinResult, type SyncStatus } from './sync-types';
import { type SyncTables, sameState } from './sync-tables';

export type Exchange = 'DONE' | 'FAILED' | 'OTHER_VERSION';

export interface SyncDeps {
  relay: Relay;
  pairings: PairingStore;
  tables: SyncTables;
  log: SyncLog;
  timing: Timing;
  /** Calls the listener when the data changes: the page's writes, and the prayers. Returns how to stop. */
  onDataChanged(listener: () => void): () => void;
  /** Makes the direct connections to the devices on this network. `null` or absent: all goes by the relay. */
  rtc?: RtcFactory | null;
}

export class Sync {
  private current: SyncStatus = 'OFFLINE';
  private readonly statusListeners = new Set<(status: SyncStatus) => void>();
  /** A second connection of the same device would push the first one out of the room. */
  private readonly connecting = new Mutex();
  private connection: RelayConnection | null = null;
  /** What this device and the relay had in common at the last exchange. */
  private synced: SyncState | null = null;
  /** Set while run() keeps the devices in sync: ends the connection's stay, so that the next exchange is at once. */
  private poke: (() => void) | null = null;
  /** Who waits for that exchange. */
  private waiters: ((result: Exchange) => void)[] = [];

  constructor(private readonly d: SyncDeps) {}

  get status(): SyncStatus {
    return this.current;
  }

  onStatus(listener: (status: SyncStatus) => void): () => void {
    this.statusListeners.add(listener);
    return () => this.statusListeners.delete(listener);
  }

  /** `false` in a build without a relay. */
  get isAvailable(): boolean {
    return this.d.relay.isSet;
  }

  get pairing(): Pairing | null {
    return this.d.pairings.get();
  }

  get log(): SyncLog {
    return this.d.log;
  }

  /** Calls the listener when the code changes: offered, joined or taken away. */
  onPairing(listener: () => void): () => void {
    return this.d.pairings.subscribe(listener);
  }

  /** Calls the listener when the log changes. */
  onLog(listener: () => void): () => void {
    return this.d.log.subscribe(listener);
  }

  get timing(): Timing {
    return this.d.timing;
  }

  /**
   * Syncs for as long as [signal] is not aborted and the device has a code: the connection stays open, so that changes
   * reach the others at once, and is renewed now and then. When it ends, as the browser does when the page is hidden,
   * what waits is sent and the status is offline.
   */
  async run(signal: AbortSignal): Promise<void> {
    if (!this.isAvailable) return;
    let running: { stop: AbortController; done: Promise<void> } | null = null;
    const stopRunning = async (): Promise<void> => {
      if (!running) return;
      running.stop.abort();
      await running.done;
      running = null;
    };
    const changed = new Channel<void>(true);
    const unsubscribe = this.d.pairings.subscribe(() => changed.send(undefined));
    let lastKey: string | null | undefined;
    try {
      while (!signal.aborted) {
        const pairing = this.d.pairings.get();
        const key = pairing ? `${pairing.code}\n${pairing.device}` : null;
        if (key !== lastKey) {
          lastKey = key;
          await stopRunning();
          if (pairing) {
            const stop = new AbortController();
            const done = this.keepInSync(pairing, linkedSignal(signal, stop.signal)).catch((failure: unknown) => {
              if (!isCancelled(failure)) this.d.log.add('FAILED', describeWithPlace(failure));
            });
            running = { stop, done };
          }
        }
        try {
          await changed.receive(signal);
        } catch (failure) {
          if (!isCancelled(failure)) throw failure;
        }
      }
    } finally {
      unsubscribe();
      await stopRunning();
      this.setStatus('OFFLINE');
    }
  }

  /**
   * One exchange now, with the relay and with a device that is there. `null` when there is nobody to sync with. While
   * run() is going, it is its next exchange, which starts at once.
   */
  async once(): Promise<Exchange | null> {
    const pairing = this.d.pairings.get();
    if (!this.isAvailable || !pairing || !pairing.isConfirmed) return null;
    const poke = this.poke;
    if (poke) {
      return new Promise<Exchange>((resolve) => {
        this.waiters.push(resolve);
        poke();
      });
    }
    await this.connecting.withLock(async () => {});
    if (!this.connecting.tryLock()) return null;
    let result: Exchange = 'FAILED';
    try {
      await this.guarded(() => this.d.tables.read(pairing.device));
      await withTimeoutOrNull(this.d.timing.onceLimit, (signal) =>
        this.attempt(() =>
          this.connect(pairing, signal, false, async (conversation) => {
            await conversation.exchangeOnce();
            await conversation.storeIfBehind();
            result = conversation.hasOtherVersion ? 'OTHER_VERSION' : conversation.isJoined ? 'DONE' : 'FAILED';
          }),
        ),
      );
    } finally {
      this.connecting.unlock();
    }
    return result;
  }

  /** Makes a code for the first other device to join with. */
  async offer(): Promise<void> {
    await this.start({ code: codeOf(newSecret()), isConfirmed: false, device: newDeviceName() });
  }

  /** Takes back an offer nobody took. */
  withdraw(): void {
    this.d.pairings.dropUnconfirmed();
  }

  /**
   * Joins the device that shows [code]. One that is already in sync with others stays with them, and brings the other
   * device in instead.
   */
  async accept(code: string): Promise<JoinResult> {
    const secret = parseCode(code);
    const current = this.d.pairings.get();
    const confirmed = current?.isConfirmed ? current : null;
    if (secret === null) return 'NOT_A_CODE';
    if (confirmed && confirmed.code === codeOf(secret)) return 'JOINED';
    if (confirmed === null) {
      await this.start({ code: codeOf(secret), isConfirmed: true, device: newDeviceName() });
      return 'JOINED';
    }
    const isJoined = await invite(this.d.relay, secret, confirmed.code, this.d.log, this.d.timing);
    return isJoined ? 'JOINED' : 'NO_ANSWER';
  }

  /** Takes this device out. It keeps what it has, and the others stay in sync with each other. */
  unpair(): void {
    this.d.pairings.clear();
  }

  private setStatus(status: SyncStatus): void {
    if (this.current === status) return;
    this.current = status;
    for (const listener of this.statusListeners) listener(status);
  }

  private async start(pairing: Pairing): Promise<void> {
    await this.d.tables.forget();
    this.d.pairings.setRelayBehind(false);
    this.d.pairings.save(pairing);
  }

  /**
   * Stays connected to the relay while the page is shown, so that the devices meet. Each stay begins with an exchange
   * and lasts until the time for a check is up, or until it is poked (sync now) or the page is hidden. A failed
   * connection is tried again after a pause that grows.
   */
  private async keepInSync(pairing: Pairing, signal: AbortSignal): Promise<void> {
    const stopWatching = this.watchChanges(pairing.device);
    this.synced = null;
    try {
      if (this.d.pairings.get()?.isConfirmed === false) await this.awaitFirstDevice(pairing, signal);
      let failures = 0;
      for (;;) {
        if (signal.aborted) throw cancelled();
        const poked = new AbortController();
        this.poke = () => poked.abort();
        let result: Exchange = 'FAILED';
        try {
          result = await this.stay(pairing, linkedSignal(signal, poked.signal));
        } catch (failure) {
          // A poke ends the stay: the exchange that comes next answers those who waited for it.
          if (signal.aborted || !isCancelled(failure)) throw failure;
        }
        if (poked.signal.aborted) continue;
        this.answerWaiters(result);
        if (result !== 'FAILED') failures = 0;
        const pause = linkedSignal(signal, poked.signal);
        try {
          if (result === 'FAILED') {
            // Changes do not hurry these: there is nobody to take them.
            await sleep(this.d.timing.retryAfter[failures] ?? this.d.timing.checkEvery, pause);
            failures++;
          } else if (result === 'OTHER_VERSION') {
            await sleep(this.d.timing.checkEvery, pause);
          }
        } catch (failure) {
          // A poke only ends the pause.
          if (!isCancelled(failure) || signal.aborted) throw failure;
        }
      }
    } catch (failure) {
      if (isCancelled(failure)) await this.flush(pairing);
      throw failure;
    } finally {
      this.poke = null;
      this.answerWaiters('FAILED');
      stopWatching();
    }
  }

  private answerWaiters(result: Exchange): void {
    for (const resolve of this.waiters.splice(0)) resolve(result);
  }

  /**
   * One connection, kept open: the exchange with the relay first, then what comes (the changes of the other devices,
   * and their direct channels) is handled until the stay is over.
   */
  private async stay(pairing: Pairing, signal: AbortSignal): Promise<Exchange> {
    return this.connecting.withLock(async () => {
      let isReached = false;
      let result: Exchange = 'FAILED';
      try {
        await this.attempt(() =>
          this.connect(pairing, signal, true, async (conversation) => {
            try {
              await conversation.exchangeOnce();
              await conversation.storeIfBehind();
              isReached = conversation.isJoined;
              result = conversation.hasOtherVersion ? 'OTHER_VERSION' : conversation.isJoined ? 'DONE' : 'FAILED';
              this.synced = conversation.agreed;
              this.answerWaiters(result);
              try {
                await conversation.stayFor(this.d.timing.checkEvery);
              } catch (failure) {
                // The connection broke while it was kept: that is a failure, and it is tried again after a pause.
                if (!isCancelled(failure)) result = 'FAILED';
                throw failure;
              }
            } finally {
              this.synced = conversation.agreed;
              conversation.close();
            }
          }),
        );
      } finally {
        if (!isReached) this.setStatus('OFFLINE');
      }
      return result;
    });
  }

  /** Stays connected until a device has taken the code and has what is here. */
  private async awaitFirstDevice(pairing: Pairing, signal: AbortSignal): Promise<void> {
    while (this.d.pairings.get()?.isConfirmed === false) {
      await this.connecting.withLock(() =>
        this.attempt(() => this.connect(pairing, signal, false, (conversation) => conversation.followUntilPaired())),
      );
      if (this.d.pairings.get()?.isConfirmed === false) {
        this.setStatus('OFFLINE');
        await sleep(this.d.timing.checkEvery, signal);
      }
    }
  }

  private async exchange(pairing: Pairing, signal: AbortSignal): Promise<Exchange> {
    return this.connecting.withLock(async () => {
      let isReached = false as boolean;
      let result: Exchange = 'FAILED';
      await this.attempt(() =>
        withTimeoutOrNull(
          this.d.timing.onceLimit,
          (connectSignal) =>
            this.connect(pairing, connectSignal, false, async (conversation) => {
              await conversation.exchangeOnce();
              await conversation.storeIfBehind();
              isReached = conversation.isJoined;
              result = conversation.hasOtherVersion ? 'OTHER_VERSION' : conversation.isJoined ? 'DONE' : 'FAILED';
              this.synced = conversation.agreed;
            }),
          signal,
        ),
      );
      if (!isReached) this.setStatus('OFFLINE');
      return result;
    });
  }

  /** What is still waiting goes as the app goes away, but not to the room of a code that has been left. */
  private async flush(pairing: Pairing): Promise<void> {
    const current = this.d.pairings.get();
    if (current?.code !== pairing.code || !current.isConfirmed) return;
    // With nothing exchanged yet it is not known what the relay has. What went directly is still to be written there.
    const differs = await this.guarded(async () => this.synced === null || !sameState(await this.d.tables.read(pairing.device), this.synced));
    if (differs === true || this.d.pairings.isRelayBehind()) {
      await withTimeoutOrNull(this.d.timing.flushLimit, (signal) => this.exchange(pairing, signal));
    }
  }

  /** Reads and writes the journal when the data changes, and tells the connection when it has been quiet a moment. */
  private watchChanges(device: string): () => void {
    let pause: ReturnType<typeof setTimeout> | undefined;
    let quiet: ReturnType<typeof setTimeout> | undefined;
    let stopped = false;
    const onChanged = () => {
      if (stopped) return;
      pause ??= setTimeout(() => {
        pause = undefined;
        if (!stopped) void this.guarded(() => this.d.tables.read(device));
      }, this.d.timing.changePause);
      clearTimeout(quiet);
      quiet = setTimeout(() => {
        quiet = undefined;
        if (stopped) return;
        this.connection?.events.send({ type: 'localChange' });
      }, this.d.timing.quietTime);
    };
    const unsubscribe = this.d.onDataChanged(onChanged);
    return () => {
      stopped = true;
      unsubscribe();
      clearTimeout(pause);
      clearTimeout(quiet);
    };
  }

  /** `null` if [block] failed, which is in the log then: the sync goes on. */
  private async guarded<T>(block: () => Promise<T>): Promise<T | null> {
    let result: T | null = null;
    await this.attempt(async () => {
      result = await block();
    });
    return result;
  }

  private async attempt(block: () => Promise<unknown>): Promise<void> {
    try {
      await block();
    } catch (failure) {
      if (isCancelled(failure)) throw failure;
      if (failure instanceof RelayFailure) this.d.log.addFailure(failure);
      else this.d.log.add('FAILED', describeWithPlace(failure));
    }
  }

  /** [direct]: the connection makes its direct channels too (the ones that stay are the stays, not the exchanges). */
  private async connect(
    pairing: Pairing,
    signal: AbortSignal,
    direct: boolean,
    talk: (conversation: Conversation) => Promise<void>,
  ): Promise<void> {
    const secret = parseCode(pairing.code);
    if (!secret) return;
    await this.d.relay.connect(
      secret,
      pairing.device,
      async (opened) => {
        this.connection = opened;
        const links =
          direct && this.d.rtc
            ? new DirectLinks({ rtc: this.d.rtc, device: pairing.device, secret, opened, timing: this.d.timing, log: this.d.log })
            : null;
        try {
          this.d.log.add('SERVER_REACHED');
          await talk(
            new Conversation({
              opened,
              device: pairing.device,
              tables: this.d.tables,
              pairings: this.d.pairings,
              setStatus: (status) => this.setStatus(status),
              status: () => this.current,
              log: this.d.log,
              join: (code) => this.start({ code, isConfirmed: true, device: newDeviceName() }),
              timing: this.d.timing,
              direct: links,
            }),
          );
        } finally {
          links?.close();
          this.connection = null;
        }
      },
      signal,
    );
  }
}

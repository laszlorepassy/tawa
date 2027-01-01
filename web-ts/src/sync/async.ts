// Small stand-ins for the coroutine tools the Kotlin sync uses: a channel, a mutex, sleeps and timeouts that can be
// cancelled through an AbortSignal (the CancellationException of Kotlin is an AbortError here), and the timing of the
// sync. The timing values are those of Sync.kt, Conversation.kt, Relay.kt and Invitation.kt; tests shorten them.

export interface Timing {
  /** One tap writes several times: the journal is read this long after the first write of a burst. */
  changePause: number;
  /** After the last write, the connection is told of the change. */
  quietTime: number;
  /** Everything is sent each time, so two changes made one after the other do not go at once. */
  sendGap: number;
  /** How often the relay is asked what the other devices left there. */
  checkEvery: number;
  /** After a failed exchange the next one comes sooner, the first times. */
  retryAfter: number[];
  flushLimit: number;
  onceLimit: number;
  /** How long an exchange waits for another device, and then for what it says. */
  peerWait: number;
  answerWait: number;
  inviteLimit: number;
  /** How long the relay gets to answer a closing before the socket is dropped. */
  closeWait: number;
  /** Browsers cannot send WebSocket pings: a text message goes instead, this often. */
  keepAlive: number;
  /** A change sent over a direct channel is to be confirmed this soon; else the server takes it. */
  directLimit: number;
  /** A direct channel is given this long to open. The sync goes by the server meanwhile, so nothing waits for it. */
  openLimit: number;
  /** A channel that did not open is offered again this long after. */
  retryDirect: number;
  /** The candidates of a direct connection are gathered this long at most, before the offer or answer is sent. */
  iceLimit: number;
  /** After the last change that went directly, the server is given the state this long later, once. */
  relayLater: number;
}

export const TIMING: Timing = {
  changePause: 1_000,
  quietTime: 2_000,
  sendGap: 10_000,
  checkEvery: 600_000,
  retryAfter: [30_000, 120_000],
  flushLimit: 5_000,
  onceLimit: 25_000,
  peerWait: 6_000,
  answerWait: 15_000,
  inviteLimit: 15_000,
  closeWait: 3_000,
  keepAlive: 90_000,
  directLimit: 5_000,
  openLimit: 20_000,
  retryDirect: 5_000,
  iceLimit: 3_000,
  relayLater: 60_000,
};

/** What a cancelled wait throws: the same as Kotlin's CancellationException, and recognised as one. */
export const cancelled = (): Error => {
  const error = new Error('Cancelled');
  error.name = 'AbortError';
  return error;
};

export const isCancelled = (failure: unknown): boolean =>
  failure instanceof Error && failure.name === 'AbortError';

/** Resolves after [ms], or rejects with a cancellation when [signal] ends first. */
export const sleep = (ms: number, signal?: AbortSignal): Promise<void> =>
  new Promise<void>((resolve, reject) => {
    if (signal?.aborted) return reject(cancelled());
    const onAbort = () => {
      clearTimeout(timer);
      reject(cancelled());
    };
    const timer = setTimeout(() => {
      signal?.removeEventListener('abort', onAbort);
      resolve();
    }, ms);
    signal?.addEventListener('abort', onAbort, { once: true });
  });

const TIMED_OUT = Symbol('timed out');

type Settled<T> = { ok: true; value: T } | { ok: false; failure: unknown };

/**
 * Runs [block] for at most [ms]. Gives `null` when the time is up: the signal the block gets is then aborted, and what
 * it was waiting for throws a cancellation, which is not an error here. The block is waited for after that, so that it
 * does no more work once this has returned (a block that ignores its signal holds this back). A cancellation of [parent]
 * is passed on to the block, and is then thrown, as Kotlin passes a cancelled coroutine on.
 */
export const withTimeoutOrNull = async <T>(
  ms: number,
  block: (signal: AbortSignal) => Promise<T>,
  parent?: AbortSignal,
): Promise<T | null> => {
  const controller = new AbortController();
  let timedOut = false;
  const passOn = () => controller.abort();
  if (parent?.aborted) controller.abort();
  parent?.addEventListener('abort', passOn, { once: true });
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<typeof TIMED_OUT>((resolve) => {
    timer = setTimeout(() => {
      timedOut = true;
      controller.abort();
      resolve(TIMED_OUT);
    }, ms);
  });
  const settled: Promise<Settled<T>> = (async (): Promise<Settled<T>> => {
    try {
      return { ok: true, value: await block(controller.signal) };
    } catch (failure) {
      return { ok: false, failure };
    }
  })();
  try {
    const result = await Promise.race([settled, timeout]);
    if (timedOut) {
      // Given up on: the block was told to stop, and its end is waited for.
      await settled;
      return null;
    }
    if (result === TIMED_OUT) return null;
    if (!result.ok) throw result.failure;
    return result.value;
  } finally {
    clearTimeout(timer);
    parent?.removeEventListener('abort', passOn);
  }
};

/**
 * A queue of values for one consumer at a time. Receivers get what was sent in order; after [close] the buffered values
 * are still given, then the failure that closed it. A conflated channel keeps only the newest value.
 */
interface Waiter<T> {
  signal: AbortSignal | undefined;
  resolve(value: T): void;
  reject(failure: unknown): void;
}

export class Channel<T> {
  private readonly queue: T[] = [];
  private readonly waiting: Waiter<T>[] = [];
  private closedWith: { failure: unknown } | null = null;

  constructor(private readonly conflated = false) {}

  send(value: T): void {
    if (this.closedWith) return;
    // A receiver that was cancelled is not given the value: it is gone, and the next one gets it.
    for (let receiver = this.waiting.shift(); receiver; receiver = this.waiting.shift()) {
      if (receiver.signal?.aborted) continue;
      receiver.resolve(value);
      return;
    }
    if (this.conflated) this.queue.length = 0;
    this.queue.push(value);
  }

  receive(signal?: AbortSignal): Promise<T> {
    if (this.queue.length > 0) return Promise.resolve(this.queue.shift() as T);
    if (this.closedWith) return Promise.reject(this.closedWith.failure);
    if (signal?.aborted) return Promise.reject(cancelled());
    return new Promise<T>((resolve, reject) => {
      const onAbort = () => {
        this.forget(waiter);
        reject(cancelled());
      };
      const waiter: Waiter<T> = {
        signal,
        resolve: (value) => {
          signal?.removeEventListener('abort', onAbort);
          resolve(value);
        },
        reject: (failure) => {
          signal?.removeEventListener('abort', onAbort);
          reject(failure);
        },
      };
      this.waiting.push(waiter);
      signal?.addEventListener('abort', onAbort, { once: true });
    });
  }

  close(failure: unknown = new Error('Closed')): void {
    if (this.closedWith) return;
    this.closedWith = { failure };
    for (const waiter of this.waiting.splice(0)) waiter.reject(failure);
  }

  private forget(waiter: Waiter<T>): void {
    const at = this.waiting.indexOf(waiter);
    if (at >= 0) this.waiting.splice(at, 1);
  }
}

/** A lock that is taken, or waited for, by one holder at a time. */
export class Mutex {
  private held = false;
  private readonly waiters: (() => void)[] = [];

  /** Takes the lock if it is free; otherwise says so at once. */
  tryLock(): boolean {
    if (this.held) return false;
    this.held = true;
    return true;
  }

  async lock(): Promise<void> {
    if (!this.held) {
      this.held = true;
      return;
    }
    await new Promise<void>((resolve) => this.waiters.push(resolve));
  }

  unlock(): void {
    const next = this.waiters.shift();
    if (next) next();
    else this.held = false;
  }

  async withLock<T>(block: () => Promise<T>): Promise<T> {
    await this.lock();
    try {
      return await block();
    } finally {
      this.unlock();
    }
  }
}

/** A signal that ends when any of [signals] ends. */
export const linkedSignal = (...signals: AbortSignal[]): AbortSignal => {
  const controller = new AbortController();
  for (const signal of signals) {
    if (signal.aborted) controller.abort();
    else signal.addEventListener('abort', () => controller.abort(), { once: true });
  }
  return controller.signal;
};

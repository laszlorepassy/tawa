// The screen wake lock of the mantra counter: asked for again when the page is shown after the browser dropped it.
import { describe, expect, it } from 'vitest';
import { keepScreenOn, type ScreenLock, type VisibilityDocument, type WakeLockApi } from './screen-wake';

class FakeLock implements ScreenLock {
  released = 0;
  private listeners: Array<() => void> = [];
  async release(): Promise<void> {
    this.released += 1;
  }
  addEventListener(_type: 'release', listener: () => void): void {
    this.listeners.push(listener);
  }
  /** What the browser does when it drops the lock, for instance when the page is hidden. */
  dropByBrowser(): void {
    for (const listener of this.listeners) listener();
  }
}

class FakeApi implements WakeLockApi {
  locks: FakeLock[] = [];
  request(_type: 'screen'): Promise<ScreenLock> {
    const lock = new FakeLock();
    this.locks.push(lock);
    return Promise.resolve(lock);
  }
}

class FakeDocument implements VisibilityDocument {
  visibilityState = 'visible';
  private listeners: Array<() => void> = [];
  addEventListener(_type: 'visibilitychange', listener: () => void): void {
    this.listeners.push(listener);
  }
  removeEventListener(_type: 'visibilitychange', listener: () => void): void {
    this.listeners = this.listeners.filter((one) => one !== listener);
  }
  /** The page is hidden or shown; the listeners hear it. */
  switchTo(state: 'visible' | 'hidden'): void {
    this.visibilityState = state;
    for (const listener of [...this.listeners]) listener();
  }
}

const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

describe('keepScreenOn', () => {
  it('asks for the lock again when the page is shown after the browser dropped it', async () => {
    const api = new FakeApi();
    const doc = new FakeDocument();
    const stop = keepScreenOn(api, doc);
    await settle();
    expect(api.locks).toHaveLength(1);

    // The app switch: the browser drops the lock and the page is hidden.
    doc.switchTo('hidden');
    api.locks[0]?.dropByBrowser();
    await settle();
    expect(api.locks).toHaveLength(1);

    // Back in the app: the counter keeps the screen on again.
    doc.switchTo('visible');
    await settle();
    expect(api.locks).toHaveLength(2);
    stop();
  });

  it('does not ask while the page is hidden', async () => {
    const api = new FakeApi();
    const doc = new FakeDocument();
    doc.visibilityState = 'hidden';
    const stop = keepScreenOn(api, doc);
    await settle();
    expect(api.locks).toHaveLength(0);
    stop();
  });

  it('releases the lock and asks no more once stopped', async () => {
    const api = new FakeApi();
    const doc = new FakeDocument();
    const stop = keepScreenOn(api, doc);
    await settle();
    stop();
    await settle();
    expect(api.locks[0]?.released).toBe(1);

    doc.switchTo('visible');
    await settle();
    expect(api.locks).toHaveLength(1);
  });

  it('does nothing without a wake lock on the device', () => {
    const doc = new FakeDocument();
    const stop = keepScreenOn(undefined, doc);
    stop();
  });
});

// One page holds the data at a time: a page that finds the lock taken waits for it, and opens the data once the other
// page lets go. A lock manager of the test stands for the browser's.
import { describe, expect, it } from 'vitest';
import { type LockSource, takeDataLock, waitForDataLock } from './db-lock';

/** A lock manager with the Web Locks rules: `ifAvailable` says at once, a waiting request is given the lock in turn. */
const lockManager = () => {
  let held = false;
  const waiting: (() => void)[] = [];
  const give = (callback: (lock: unknown) => unknown, resolve: (value: unknown) => void) => {
    held = true;
    Promise.resolve(callback({})).then((value) => {
      held = false;
      resolve(value);
      waiting.shift()?.();
    });
  };
  const source: LockSource = {
    request: (_name, options, callback) =>
      new Promise((resolve) => {
        if (!held) return give(callback, resolve);
        if (options.ifAvailable) return resolve(callback(null));
        waiting.push(() => give(callback, resolve));
      }),
  };
  return {
    source,
    isHeld: () => held,
    /** Another page takes the lock; the returned function lets it go. */
    otherPageHolds(): () => void {
      held = true;
      let letGo!: () => void;
      new Promise<void>((resolve) => (letGo = resolve)).then(() => {
        held = false;
        waiting.shift()?.();
      });
      return letGo;
    },
  };
};

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

describe('takeDataLock', () => {
  it('gets the lock at once when it is free, and keeps it while the data is open', async () => {
    const manager = lockManager();
    let ran = false;
    expect(
      await takeDataLock(manager.source, async () => {
        ran = true;
        return true;
      }),
    ).toBe('free');
    await tick();
    expect(ran).toBe(true);
    expect(manager.isHeld()).toBe(true);
  });

  it('lets the lock go at once when the data did not open', async () => {
    const manager = lockManager();
    expect(await takeDataLock(manager.source, async () => false)).toBe('free');
    await tick();
    expect(manager.isHeld()).toBe(false);
  });

  it('is busy, and runs nothing, while another page holds the lock', async () => {
    const manager = lockManager();
    manager.otherPageHolds();
    let ran = false;
    expect(
      await takeDataLock(manager.source, async () => {
        ran = true;
        return true;
      }),
    ).toBe('busy');
    await tick();
    expect(ran).toBe(false);
  });

  it('without a lock source the page is alone and runs at once', async () => {
    let ran = false;
    expect(
      await takeDataLock(undefined, async () => {
        ran = true;
        return true;
      }),
    ).toBe('free');
    expect(ran).toBe(true);
  });
});

describe('waitForDataLock', () => {
  it('opens the data once the other page lets go, and not before', async () => {
    const manager = lockManager();
    const letGo = manager.otherPageHolds();
    let opened = 0;
    void waitForDataLock(manager.source, async () => {
      opened++;
      return true;
    });
    await tick();
    expect(opened).toBe(0);
    letGo();
    await tick();
    await tick();
    expect(opened).toBe(1);
    expect(manager.isHeld()).toBe(true);
  });

  it('the same page can retry after the other let go, and gets the data then', async () => {
    const manager = lockManager();
    const letGo = manager.otherPageHolds();
    expect(await takeDataLock(manager.source, async () => true)).toBe('busy');
    letGo();
    await tick();
    expect(manager.isHeld()).toBe(false);
    expect(await takeDataLock(manager.source, async () => true)).toBe('free');
  });
});

// Keeps the screen on while a page shows a counter (as ui/sitting/sitting-device.ts does for a sitting). The browser
// drops a wake lock when the page is hidden, so it is asked for again when the page is shown, for as long as the
// returned stop function has not been called. Without a wake lock on the device, nothing happens.

export interface ScreenLock {
  release(): Promise<void>;
  addEventListener(type: 'release', listener: () => void): void;
}

export interface WakeLockApi {
  request(type: 'screen'): Promise<ScreenLock>;
}

export interface VisibilityDocument {
  readonly visibilityState: string;
  addEventListener(type: 'visibilitychange', listener: () => void): void;
  removeEventListener(type: 'visibilitychange', listener: () => void): void;
}

/** Starts keeping the screen on; the result stops it and gives the lock back. */
export const keepScreenOn = (api: WakeLockApi | undefined, doc: VisibilityDocument): (() => void) => {
  let wanted = true;
  let sentinel: ScreenLock | null = null;

  const request = (): void => {
    if (!wanted || sentinel !== null || !api || doc.visibilityState !== 'visible') return;
    api.request('screen').then(
      (lock) => {
        if (wanted && sentinel === null) {
          sentinel = lock;
          lock.addEventListener('release', () => {
            if (sentinel === lock) sentinel = null;
          });
        } else {
          lock.release().catch(() => {});
        }
      },
      () => {},
    );
  };

  doc.addEventListener('visibilitychange', request);
  request();

  return () => {
    wanted = false;
    doc.removeEventListener('visibilitychange', request);
    const lock = sentinel;
    sentinel = null;
    lock?.release().catch(() => {});
  };
};

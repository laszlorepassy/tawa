// WebSync.kt: the sync runs while the page is in front, and only then. A hidden page closes its connection to the relay,
// and connects again when it is shown. Nothing syncs in the background.
import type { Sync } from './sync';

/** Keeps [sync] running while the page is visible. Returns how to stop watching the page. */
export const keepSyncWhileVisible = (sync: Sync): (() => void) => {
  let controller: AbortController | null = null;
  // A run that is ending is waited for, so that two never share the connection.
  let previous: Promise<void> = Promise.resolve();
  const update = () => {
    if (document.visibilityState === 'visible') {
      if (controller) return;
      const started = new AbortController();
      controller = started;
      previous = previous.then(() => sync.run(started.signal)).catch((failure: unknown) => console.error(failure));
    } else if (controller) {
      controller.abort();
      controller = null;
    }
  };
  document.addEventListener('visibilitychange', update);
  update();
  return () => {
    document.removeEventListener('visibilitychange', update);
    controller?.abort();
    controller = null;
  };
};

// The reactive state of the sync for the screens: its status, the code it has, and its log. The screens read these;
// `bindSync` keeps them in step with a Sync (SyncViewModel.kt).
import type { Pairing } from './pairing-store';
import type { Sync } from './sync';
import type { SyncLogEntry } from './sync-log';
import type { SyncStatus } from './sync-types';

const state = $state({
  status: 'OFFLINE' as SyncStatus,
  pairing: null as Pairing | null,
  log: [] as SyncLogEntry[],
  isAvailable: false,
});

/** What the screens show. */
export const syncView = {
  get status(): SyncStatus {
    return state.status;
  },
  get pairing(): Pairing | null {
    return state.pairing;
  },
  get log(): SyncLogEntry[] {
    return state.log;
  },
  get isAvailable(): boolean {
    return state.isAvailable;
  },
};

/** Follows [sync] until the returned function is called. */
export const bindSync = (sync: Sync): (() => void) => {
  const refresh = () => {
    state.status = sync.status;
    state.pairing = sync.pairing;
    state.log = sync.log.entries();
    state.isAvailable = sync.isAvailable;
  };
  refresh();
  const stops = [sync.onStatus(refresh), sync.onPairing(refresh), sync.onLog(refresh)];
  return () => stops.forEach((stop) => stop());
};

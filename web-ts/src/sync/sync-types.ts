// The states the sync reports, as SyncStatus.kt and SyncViewModel.kt have them.

/** The relay cannot be reached; no other device is connected; connected to one; or the other app's version is too old/new. */
export type SyncStatus = 'OFFLINE' | 'WAITING' | 'CONNECTED' | 'OTHER_VERSION';

export type JoinResult = 'JOINED' | 'NOT_A_CODE' | 'NO_ANSWER';

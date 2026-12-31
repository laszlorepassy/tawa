// Which text says what the sync reports: the kinds of the log, the states, the results of a join and the camera's
// problems. The texts are the Kotlin app's, or the web's own (web_ prefix) where the web needs more.
import type { TextKey } from '../i18n.svelte';
import type { SyncLogKind } from '../../sync/sync-log';
import type { JoinResult, SyncStatus } from '../../sync/sync-types';

export const LOG_TEXT: Record<SyncLogKind, TextKey> = {
  SERVER_REACHED: 'sync_log_server_reached',
  NO_SERVER: 'sync_log_no_server',
  LOST: 'sync_log_lost',
  PEER_HERE: 'sync_log_peer_here',
  PEER_GONE: 'sync_log_peer_gone',
  IN_SYNC: 'sync_log_in_sync',
  UNREADABLE: 'sync_log_unreadable',
  OTHER_VERSION: 'sync_log_other_version',
  NO_ANSWER: 'sync_log_no_answer',
  FAILED: 'sync_log_failed',
  STORED: 'sync_log_stored',
  DIRECT_OPEN: 'web_sync_log_direct_open',
  DIRECT: 'web_sync_log_direct',
  DIRECT_FAILED: 'web_sync_log_direct_failed',
};

/** The kinds that say the sync did not work. */
export const FAILED_KINDS: ReadonlySet<SyncLogKind> = new Set<SyncLogKind>([
  'NO_SERVER',
  'LOST',
  'UNREADABLE',
  'OTHER_VERSION',
  'NO_ANSWER',
  'FAILED',
]);

export const STATUS_TEXT: Record<SyncStatus, TextKey> = {
  OFFLINE: 'sync_status_offline',
  WAITING: 'sync_status_waiting',
  CONNECTED: 'sync_status_connected',
  OTHER_VERSION: 'sync_status_other_version',
};

export const JOIN_TEXT: Record<JoinResult, TextKey> = {
  JOINED: 'sync_joined',
  NOT_A_CODE: 'sync_not_code',
  NO_ANSWER: 'sync_no_answer',
};

/** The camera and the photos: why a code cannot be read from them. */
export type CameraProblem = 'denied' | 'missing' | 'unsupported' | 'failed';

export const CAMERA_TEXT: Record<CameraProblem, TextKey> = {
  denied: 'web_sync_camera_denied',
  missing: 'web_sync_camera_missing',
  unsupported: 'web_sync_camera_unsupported',
  failed: 'web_sync_camera_failed',
};

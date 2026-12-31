// The items of `sync_items` as the sync reads them, and as they are written (SyncItemEntity in SyncItem.kt).
import type { SyncKind, SyncItem, SyncKey, SyncContent } from './items';
import { decodeItem, encodeContent } from './items';
import type { SyncItemRow } from '../data/queries';

/** An item of the journal, as stored: the row it belongs to on this device, if any. */
export const itemOfRow = (row: SyncItemRow): SyncItem =>
  decodeItem({
    key: { kind: row.kind, practice: row.practice, uid: row.uid },
    at: row.atEpochMs,
    content: row.content === null ? null : (JSON.parse(row.content) as unknown),
    aliasOf: row.aliasOf,
  });

export const rowOfItem = (item: SyncItem, localId: number | null): SyncItemRow => ({
  kind: item.key.kind,
  practice: item.key.practice,
  uid: item.key.uid,
  atEpochMs: item.at,
  content: item.content === null ? null : JSON.stringify(encodeContent(item.content)),
  aliasOf: item.aliasOf,
  localId,
});

/** The stored key of a row. */
export const keyOfRow = (row: SyncItemRow): SyncKey => ({ kind: row.kind as SyncKind, practice: row.practice, uid: row.uid });

/** The content of a row as the sync reads it, `null` when there is none. */
export const contentOfRow = (row: SyncItemRow): SyncContent | null => itemOfRow(row).content;

/** Two rows are the same when every column is. */
export const sameRow = (a: SyncItemRow | undefined, b: SyncItemRow | undefined): boolean =>
  a !== undefined && b !== undefined && JSON.stringify(a) === JSON.stringify(b);

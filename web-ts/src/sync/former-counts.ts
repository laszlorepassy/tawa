// Port of FormerCounts.kt: what `sync_items` of the first version says without the single mantras, so that devices
// which knew the same go on knowing the same.
import type { SyncItemRow } from '../data/queries';
import { MANTRAS_PER_MALA } from '../domain/stats';
import { type EntryContent, type SyncContent, type SyncItem, type SyncState, dayKey, offsetKey, originKey } from './items';
import { changedItem } from './items';
import { contentOfFormerRow, itemOfRow, rowOfItem } from './item-rows';

/** Kinds of the first version: single mantras each device added, and the malas they filled together. */
const LOOSE = 'LOOSE';
const FILLED = 'FILLED';
/** In a `LOOSE`, what two devices had both, not a device. */
const COPIED = 'copied by ';

export const withoutSharedMantras = (rows: SyncItemRow[]): SyncItemRow[] => {
  const former = rows.filter((r) => r.kind === LOOSE || r.kind === FILLED);
  if (former.length === 0) return rows;
  const others = rows.filter((r) => r.kind !== LOOSE && r.kind !== FILLED);
  const result = new Map<string, SyncItemRow>();
  const tripleOf = (r: { kind: string; practice: string; uid: string }) => JSON.stringify([r.kind, r.practice, r.uid]);
  for (const r of others) result.set(tripleOf(r), r);
  const put = (item: SyncItem) => {
    const row = rowOfItem(item, null);
    result.set(tripleOf(row), row);
  };

  const loose = former.filter((r) => r.kind === LOOSE);
  const filled = former.filter((r) => r.kind === FILLED);
  for (const r of loose.filter((x) => !x.uid.startsWith(COPIED))) {
    put({ key: originKey(r.practice, r.uid), at: 0, content: null, aliasOf: null });
  }
  for (const r of filled) {
    const mala = contentOfFormerRow(r) as EntryContent | null;
    if (!mala || mala.type !== 'entry') continue;
    put({
      key: dayKey(r.practice, mala.date, `filled ${r.uid}`),
      at: 0,
      content: { type: 'amount', amount: mala.value ?? 1 },
      aliasOf: null,
    });
  }
  const byPractice = new Map<string, SyncItemRow[]>();
  for (const r of loose) byPractice.set(r.practice, [...(byPractice.get(r.practice) ?? []), r]);
  for (const [practice, group] of byPractice) {
    const sum = group.reduce((total, r) => {
      const c: SyncContent | null = contentOfFormerRow(r);
      return total + (c && c.type === 'amount' ? c.amount : 0);
    }, 0);
    // Malas broken for mantras taken back on several devices were taken off the starting total.
    const broken = Math.floor(sum / MANTRAS_PER_MALA);
    if (broken >= 0) continue;
    const offsetRow = others.find((r) => r.kind === 'OFFSET' && r.practice === practice);
    const offset = offsetRow ? itemOfRow(offsetRow) : { key: offsetKey(practice), at: 0, content: null, aliasOf: null };
    const amount = (offset.content && offset.content.type === 'amount' ? offset.content.amount : 0) + broken;
    put(changedItem(offset, { type: 'amount', amount }, 0));
  }
  return [...result.values()];
};

export type { SyncState };

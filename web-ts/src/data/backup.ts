// The backup file, as the Kotlin apps write and read it (`portability/BackupDto.kt`, `BackupExporter.kt`,
// `BackupImporter.kt`, `BackupMapper.kt`). Keep names, types, key order and defaults in step with those.
import { MAX_DAILY_GOAL, MAX_MANTRA_GOAL, MAX_TIMER_MINUTES, MAX_WEEKLY_GOAL, MIN_DAILY_GOAL, MIN_TIMER_MINUTES, PRACTICE_TYPES } from '../domain/model';
import type { EntryStatus, Instant, LocalDate, PracticeType } from '../domain/model';
import { type Data, type EntryRow, NO_SLOT, type PracticeRow } from './rows';
import { type Settings, readSettings } from './export';

export const BACKUP_FORMAT_NAME = 'tawa.backup';
/** The version this app writes. Files of a newer version are refused whole. */
export const CURRENT_BACKUP_FORMAT_VERSION = 2;
/** The version of a file without an untimed practice: the apps from before those can still read it. */
const FORMAT_VERSION_BEFORE_UNTIMED = 1;
/** As `MANTRAS_PER_MALA` in the Kotlin code. */
export const MANTRAS_PER_MALA = 108;
const MINUTES_PER_DAY = 24 * 60;
const ENTRY_STATUSES: readonly string[] = ['COMPLETED', 'MISSED', 'SKIPPED'];

export type JsonValue = string | number | boolean | null | JsonValue[] | { [key: string]: JsonValue };

export interface BackupFile {
  format: string;
  formatVersion: number;
  /** ISO instant, as `Instant.toString()` writes it. */
  exportedAt: string;
  /** The IANA zone id of the exporting device. */
  exportedAtZone: string;
  practices: BackupPractice[];
  /** `null` in files of earlier versions. */
  settings: Record<string, JsonValue> | null;
}

export interface BackupPractice {
  id: number;
  name: string;
  colorArgb: number;
  notes: string | null;
  archived: boolean;
  archivedAt: string | null;
  createdAt: string;
  slots: BackupSlot[];
  entries: BackupEntry[];
  timerMinutes: number;
  practiceType: string;
  dailyGoal: number;
  malaOffset: number;
  mantraOrder: number | null;
  looseMantras: number;
  mantraGoal: number | null;
  weeklyGoal: number | null;
}

export interface BackupSlot {
  id: number;
  minuteOfDay: number;
  enabled: boolean;
}

/** `slotId` is `null` for an entry without a reminder time, negative for an extra sitting or malas. */
export interface BackupEntry {
  date: string;
  slotId: number | null;
  status: string;
  value: number | null;
  answeredAt: string;
  source: string;
  minutes: number | null;
  minuteOfDay: number | null;
  note: string | null;
}

/** Why an import was refused, as `ImportFailure` in the Kotlin code. */
export type ImportFailure = { kind: 'malformed' } | { kind: 'unsupportedVersion'; fileVersion: number };

/** Thrown by [parseAndValidate], before anything is written. */
export class BackupError extends Error {
  readonly failure: ImportFailure;

  constructor(failure: ImportFailure) {
    super(`Backup rejected: ${failure.kind}`);
    this.name = 'BackupError';
    this.failure = failure;
  }
}

/** A file with an untimed practice needs the newer version, so that the apps from before refuse it. */
export const formatVersionOf = (practices: BackupPractice[]): number =>
  practices.some((p) => p.practiceType === 'UNTIMED') ? CURRENT_BACKUP_FORMAT_VERSION : FORMAT_VERSION_BEFORE_UNTIMED;

const localZone = (): string => Intl.DateTimeFormat().resolvedOptions().timeZone;

/** `Instant.toString()`: no fraction when it is a whole second, else milliseconds. */
const isoInstant = (ms: Instant): string => {
  const text = new Date(ms).toISOString();
  return ms % 1000 === 0 ? text.replace('.000Z', 'Z') : text;
};

// ---- Writing

export const buildBackup = (data: Data, settings: Settings, now: Instant, zone: string = localZone()): BackupFile => {
  const practices: BackupPractice[] = data.practices.map((p) => ({
    id: p.id,
    name: p.name,
    colorArgb: p.colorArgb,
    notes: p.notes,
    archived: p.archived,
    archivedAt: p.archivedAt,
    createdAt: p.createdAt,
    slots: data.slots
      .filter((s) => s.practiceId === p.id)
      .map((s) => ({ id: s.id, minuteOfDay: s.minuteOfDay, enabled: s.enabled })),
    entries: data.entries.filter((e) => e.practiceId === p.id).map(toBackupEntry),
    timerMinutes: p.timerMinutes,
    practiceType: p.practiceType,
    dailyGoal: p.dailyGoal,
    malaOffset: p.malaOffset,
    mantraOrder: p.mantraOrder,
    looseMantras: p.looseMantras,
    mantraGoal: p.mantraGoal,
    weeklyGoal: p.weeklyGoal,
  }));
  return {
    format: BACKUP_FORMAT_NAME,
    formatVersion: formatVersionOf(practices),
    exportedAt: isoInstant(now),
    exportedAtZone: zone,
    practices,
    settings: readSettings(settings),
  };
};

const toBackupEntry = (e: EntryRow): BackupEntry => ({
  date: e.date,
  slotId: e.slotId === NO_SLOT ? null : e.slotId,
  status: e.status,
  value: e.value,
  answeredAt: e.answeredAt,
  source: e.source,
  minutes: e.minutes,
  minuteOfDay: e.minuteOfDay,
  note: e.note,
});

/*
 * kotlinx.serialization writes every property without a default, null included, and leaves out those equal to their
 * default. `undefined` below is how a property is left out; the writer skips it.
 */
const entryTree = (e: BackupEntry) => ({
  date: e.date,
  slotId: e.slotId,
  status: e.status,
  value: e.value ?? undefined,
  answeredAt: e.answeredAt,
  source: e.source,
  minutes: e.minutes ?? undefined,
  minuteOfDay: e.minuteOfDay ?? undefined,
  note: e.note ?? undefined,
});

const practiceTree = (p: BackupPractice) => ({
  id: p.id,
  name: p.name,
  colorArgb: p.colorArgb,
  notes: p.notes,
  archived: p.archived,
  archivedAt: p.archivedAt,
  createdAt: p.createdAt,
  slots: p.slots.map((s) => ({ id: s.id, minuteOfDay: s.minuteOfDay, enabled: s.enabled })),
  entries: p.entries.map(entryTree),
  timerMinutes: p.timerMinutes,
  practiceType: p.practiceType,
  dailyGoal: p.dailyGoal,
  malaOffset: p.malaOffset,
  mantraOrder: p.mantraOrder ?? undefined,
  looseMantras: p.looseMantras === 0 ? undefined : p.looseMantras,
  mantraGoal: p.mantraGoal ?? undefined,
  weeklyGoal: p.weeklyGoal ?? undefined,
});

/** kotlinx's pretty print: four spaces, `"key": value`, `[]` and `{}` when empty, no newline at the end. */
const write = (value: unknown, depth: number): string => {
  if (value === null) return 'null';
  if (typeof value === 'string') return JSON.stringify(value);
  if (typeof value === 'number' || typeof value === 'boolean') return String(value);
  const inner = '    '.repeat(depth + 1);
  const outer = '    '.repeat(depth);
  if (Array.isArray(value)) {
    if (value.length === 0) return '[]';
    return `[\n${value.map((item) => inner + write(item, depth + 1)).join(',\n')}\n${outer}]`;
  }
  const fields = Object.entries(value as Record<string, unknown>).filter(([, v]) => v !== undefined);
  if (fields.length === 0) return '{}';
  return `{\n${fields.map(([k, v]) => `${inner}${JSON.stringify(k)}: ${write(v, depth + 1)}`).join(',\n')}\n${outer}}`;
};

export const serialize = (backup: BackupFile): string =>
  write(
    {
      format: backup.format,
      formatVersion: backup.formatVersion,
      exportedAt: backup.exportedAt,
      exportedAtZone: backup.exportedAtZone,
      practices: backup.practices.map(practiceTree),
      settings: backup.settings ?? undefined,
    },
    0,
  );

// ---- File name

const FILE_START = 'tawa-backup-';
const FILE_END = '.json';
const FILE_PATTERN = /^tawa-backup-(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2})(\d{2})\.json$/;

/** The local date and time of [ms] in [zone]: `YYYY-MM-DD` and `HH:mm:ss`. */
const zonedClock = (ms: Instant, zone: string): { date: string; time: string } => {
  const p = Object.fromEntries(
    new Intl.DateTimeFormat('en-US', {
      timeZone: zone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    })
      .formatToParts(ms)
      .map((part) => [part.type, part.value] as const),
  ) as Record<string, string>;
  return { date: `${p.year}-${p.month}-${p.day}`, time: `${p.hour}:${p.minute}:${p.second}` };
};

/** `tawa-backup-20261223-184500.json`, the time in [zone]. */
export const backupFileName = (now: Instant, zone: string = localZone()): string => {
  const { date, time } = zonedClock(now, zone);
  return `${FILE_START}${date.replaceAll('-', '')}-${time.replaceAll(':', '')}${FILE_END}`;
};

/** When the file named by [backupFileName] was made, as `YYYY-MM-DDTHH:mm:ss`; `null` for any other name. */
export const backupTime = (fileName: string): string | null => {
  const m = FILE_PATTERN.exec(fileName);
  if (m === null) return null;
  const date = `${m[1]}-${m[2]}-${m[3]}`;
  const [hour, minute, second] = [m[4] ?? '', m[5] ?? '', m[6] ?? ''];
  if (!isDateText(date) || Number(hour) > 23 || Number(minute) > 59 || Number(second) > 59) return null;
  return `${date}T${hour}:${minute}:${second}`;
};

// ---- Reading and validation

/** JSON numbers that are integers in the Kotlin sense: no fraction, no exponent. `JSON.parse` alone would take `1.0`. */
const INTEGER_TEXT = /^-?(0|[1-9][0-9]*)$/;

/** Every number whose text is not an integer becomes `NaN`, which no integer field accepts. Settings ignore numbers. */
const parseJson = (text: string): unknown =>
  JSON.parse(text, (_key: string, value: unknown, context?: { source?: string }) =>
    typeof value === 'number' && context?.source !== undefined && !INTEGER_TEXT.test(context.source)
      ? Number.NaN
      : value,
  );

type Obj = Record<string, unknown>;

const malformed = (): never => {
  throw new BackupError({ kind: 'malformed' });
};

const isInt = (v: unknown): v is number =>
  typeof v === 'number' && Number.isInteger(v) && v >= -2147483648 && v <= 2147483647;
const isLong = (v: unknown): v is number => typeof v === 'number' && Number.isSafeInteger(v);

const asObject = (v: unknown): Obj =>
  typeof v === 'object' && v !== null && !Array.isArray(v) ? (v as Obj) : malformed();

/** A key that must be there. */
const field = (o: Obj, key: string): unknown => (Object.hasOwn(o, key) ? o[key] : malformed());

const readStr = (o: Obj, key: string): string => {
  const v = field(o, key);
  return typeof v === 'string' ? v : malformed();
};
const readBool = (o: Obj, key: string): boolean => {
  const v = field(o, key);
  return typeof v === 'boolean' ? v : malformed();
};
const readInt = (o: Obj, key: string): number => {
  const v = field(o, key);
  return isInt(v) ? v : malformed();
};
const readLong = (o: Obj, key: string): number => {
  const v = field(o, key);
  return isLong(v) ? v : malformed();
};
const readList = (o: Obj, key: string): unknown[] => {
  const v = field(o, key);
  return Array.isArray(v) ? v : malformed();
};
const readObject = (o: Obj, key: string): Obj => asObject(field(o, key));

/** A key that must be there, and may be `null`. */
const orNull =
  <T>(read: (o: Obj, key: string) => T) =>
  (o: Obj, key: string): T | null =>
    field(o, key) === null ? null : read(o, key);

/** A key that may be left out, which then takes [fallback]. */
const optional =
  <T>(read: (o: Obj, key: string) => T, fallback: T) =>
  (o: Obj, key: string): T => (Object.hasOwn(o, key) ? read(o, key) : fallback);

/** A key that may be left out or `null`; both mean `null`. */
const optionalOrNull =
  <T>(read: (o: Obj, key: string) => T) =>
  (o: Obj, key: string): T | null =>
    Object.hasOwn(o, key) ? orNull(read)(o, key) : null;

const readSlot = (v: unknown): BackupSlot => {
  const o = asObject(v);
  return { id: readLong(o, 'id'), minuteOfDay: readInt(o, 'minuteOfDay'), enabled: readBool(o, 'enabled') };
};

const readEntry = (v: unknown): BackupEntry => {
  const o = asObject(v);
  return {
    date: readStr(o, 'date'),
    slotId: orNull(readLong)(o, 'slotId'),
    status: readStr(o, 'status'),
    value: optionalOrNull(readInt)(o, 'value'),
    answeredAt: readStr(o, 'answeredAt'),
    source: readStr(o, 'source'),
    minutes: optionalOrNull(readInt)(o, 'minutes'),
    minuteOfDay: optionalOrNull(readInt)(o, 'minuteOfDay'),
    note: optionalOrNull(readStr)(o, 'note'),
  };
};

const readPractice = (v: unknown): BackupPractice => {
  const o = asObject(v);
  return {
    id: readLong(o, 'id'),
    name: readStr(o, 'name'),
    colorArgb: readInt(o, 'colorArgb'),
    notes: orNull(readStr)(o, 'notes'),
    archived: readBool(o, 'archived'),
    archivedAt: orNull(readStr)(o, 'archivedAt'),
    createdAt: readStr(o, 'createdAt'),
    slots: readList(o, 'slots').map(readSlot),
    entries: readList(o, 'entries').map(readEntry),
    timerMinutes: readInt(o, 'timerMinutes'),
    practiceType: readStr(o, 'practiceType'),
    dailyGoal: readInt(o, 'dailyGoal'),
    malaOffset: readInt(o, 'malaOffset'),
    mantraOrder: optionalOrNull(readInt)(o, 'mantraOrder'),
    looseMantras: optional(readInt, 0)(o, 'looseMantras'),
    mantraGoal: optionalOrNull(readInt)(o, 'mantraGoal'),
    weeklyGoal: optionalOrNull(readInt)(o, 'weeklyGoal'),
  };
};

const readBackup = (v: unknown): BackupFile => {
  const o = asObject(v);
  return {
    format: readStr(o, 'format'),
    formatVersion: readInt(o, 'formatVersion'),
    exportedAt: readStr(o, 'exportedAt'),
    exportedAtZone: readStr(o, 'exportedAtZone'),
    practices: readList(o, 'practices').map(readPractice),
    settings: optionalOrNull(readSettingsObject)(o, 'settings'),
  };
};

/** The settings object: any JSON values, read later by key. */
const readSettingsObject = (o: Obj, key: string): Record<string, JsonValue> =>
  asObject(field(o, key)) as Record<string, JsonValue>;

const DATE_TEXT = /^(\d{4})-(\d{2})-(\d{2})$/;
const INSTANT_TEXT = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(\.\d{1,9})?(Z|[+-](\d{2}):(\d{2}))$/;

const isLeapYear = (y: number): boolean => (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0;
const daysInMonth = (y: number, month: number): number =>
  [31, isLeapYear(y) ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][month - 1] ?? 0;

/** An ISO date that exists: `2026-02-30` does not. */
const isDateText = (text: string): boolean => {
  const m = DATE_TEXT.exec(text);
  if (m === null) return false;
  const y = Number(m[1]);
  const month = Number(m[2]);
  const day = Number(m[3]);
  return month >= 1 && month <= 12 && day >= 1 && day <= daysInMonth(y, month);
};

/** An ISO instant with a date that exists, a time of day, and an offset (or `Z`). */
const isInstantText = (text: string): boolean => {
  const m = INSTANT_TEXT.exec(text);
  if (m === null) return false;
  const hour = Number(m[4]);
  const minute = Number(m[5]);
  const second = Number(m[6]);
  const offsetHour = m[9] === undefined ? 0 : Number(m[9]);
  const offsetMinute = m[10] === undefined ? 0 : Number(m[10]);
  return (
    isDateText(`${m[1]}-${m[2]}-${m[3]}`) &&
    hour <= 23 &&
    minute <= 59 &&
    second <= 59 &&
    offsetHour <= 23 &&
    offsetMinute <= 59
  );
};

const isTime = (minuteOfDay: number): boolean => minuteOfDay >= 0 && minuteOfDay < MINUTES_PER_DAY;
const allDistinct = <T>(items: T[]): boolean => new Set(items).size === items.length;

const entryIsValid = (e: BackupEntry): boolean =>
  isDateText(e.date) &&
  isInstantText(e.answeredAt) &&
  ENTRY_STATUSES.includes(e.status) &&
  (e.value ?? 0) >= 0 &&
  (e.minutes ?? 0) >= 0 &&
  isTime(e.minuteOfDay ?? 0);

/** Whether the app can work with every value: one bad date in the database would stop it at each start. */
const practiceIsValid = (p: BackupPractice): boolean =>
  isInstantText(p.createdAt) &&
  (p.archivedAt === null || isDateText(p.archivedAt)) &&
  p.slots.every((s) => s.id > 0 && isTime(s.minuteOfDay)) &&
  allDistinct(p.slots.map((s) => s.id)) &&
  allDistinct(p.slots.map((s) => s.minuteOfDay)) &&
  p.entries.every(entryIsValid) &&
  allDistinct(p.entries.map((e) => `${e.date} ${e.slotId ?? NO_SLOT}`));

/**
 * Reads [json] as a backup and checks it the way the Kotlin app does. Throws [BackupError]; never writes. Keys it does
 * not know are ignored.
 */
export const parseAndValidate = (json: string): BackupFile => {
  const backup = readBackup(parseOrMalformed(json));
  if (backup.formatVersion > CURRENT_BACKUP_FORMAT_VERSION) {
    throw new BackupError({ kind: 'unsupportedVersion', fileVersion: backup.formatVersion });
  }
  if (backup.format !== BACKUP_FORMAT_NAME || !backup.practices.every(practiceIsValid)) {
    throw new BackupError({ kind: 'malformed' });
  }
  return backup;
};

const parseOrMalformed = (json: string): unknown => {
  try {
    return parseJson(json);
  } catch {
    return malformed();
  }
};

// ---- Conversion to rows. New ids are counted from 1, as the database gives them.

const clamp = (x: number, low: number, high: number): number => Math.min(Math.max(x, low), high);
const positiveOrNull = (v: number | null, max: number): number | null => (v !== null && v > 0 ? Math.min(v, max) : null);

const practiceTypeOf = (name: string): PracticeType => PRACTICE_TYPES.find((t) => t === name) ?? 'TIMED';

const practiceRow = (p: BackupPractice, id: number): PracticeRow => ({
  id,
  name: p.name,
  colorArgb: p.colorArgb,
  notes: p.notes,
  archived: p.archived,
  archivedAt: p.archivedAt,
  createdAt: p.createdAt,
  timerMinutes: clamp(p.timerMinutes, MIN_TIMER_MINUTES, MAX_TIMER_MINUTES),
  practiceType: practiceTypeOf(p.practiceType),
  dailyGoal: clamp(p.dailyGoal, MIN_DAILY_GOAL, MAX_DAILY_GOAL),
  malaOffset: p.malaOffset,
  mantraOrder: p.mantraOrder,
  looseMantras: clamp(p.looseMantras, 0, MANTRAS_PER_MALA - 1),
  mantraGoal: positiveOrNull(p.mantraGoal, MAX_MANTRA_GOAL),
  weeklyGoal: positiveOrNull(p.weeklyGoal, MAX_WEEKLY_GOAL),
});

/** Malas have no time, only their day. */
const malaTime = (date: LocalDate): string => `${date}T00:00:00Z`;
const isMalaDay = (e: EntryRow): boolean => e.slotId < 0 && e.value !== null;

/**
 * An entry whose reminder time is not in the file belongs to no slot. What was done is kept as an extra of its day
 * (a negative slot id); its "No" and "Skip" mean nothing without the time, so they go.
 */
const withExtras = (p: BackupPractice): BackupEntry[] => {
  const known = new Set(p.slots.map((s) => s.id));
  const isOrphan = (e: BackupEntry): boolean => (e.slotId ?? NO_SLOT) > NO_SLOT && !known.has(e.slotId ?? NO_SLOT);
  const orphans = p.entries.filter(isOrphan);
  const kept = p.entries.filter((e) => !isOrphan(e));
  const lowest = new Map<LocalDate, number>();
  for (const e of kept) {
    lowest.set(e.date, Math.min(lowest.get(e.date) ?? NO_SLOT, e.slotId ?? NO_SLOT));
  }
  const extras = orphans
    .filter((e) => e.status === 'COMPLETED')
    .map((e) => {
      const extraId = (lowest.get(e.date) ?? NO_SLOT) - 1;
      lowest.set(e.date, extraId);
      return { ...e, slotId: extraId };
    });
  return [...kept, ...extras];
};

/** Malas said on one day become one entry of that day, the sum; the time of malas is the day's start. */
const withMalasByDay = (rows: EntryRow[]): EntryRow[] => {
  const dated = rows.map((e): EntryRow => (e.value === null ? e : { ...e, answeredAt: malaTime(e.date), minuteOfDay: null }));
  const others = dated.filter((e) => !isMalaDay(e));
  const days = new Map<LocalDate, EntryRow[]>();
  for (const e of dated.filter(isMalaDay)) {
    days.set(e.date, [...(days.get(e.date) ?? []), e]);
  }
  const merged = [...days.values()].map((day) => {
    const top = day.reduce((a, b) => (b.slotId > a.slotId ? b : a));
    return { ...top, value: day.reduce((sum, e) => sum + (e.value ?? 0), 0) };
  });
  return [...others, ...merged];
};

const entryRows = (p: BackupPractice, practiceId: number, slotIds: Map<number, number>): EntryRow[] => {
  const times = new Map(p.slots.map((s) => [s.id, s.minuteOfDay] as const));
  const rows = withExtras(p).map((e): EntryRow => {
    const fileSlot = e.slotId ?? NO_SLOT;
    return {
      practiceId,
      date: e.date,
      slotId: slotIds.get(fileSlot) ?? fileSlot,
      status: e.status as EntryStatus,
      value: e.value,
      answeredAt: e.answeredAt,
      source: e.source,
      minutes: e.minutes,
      minuteOfDay: e.minuteOfDay ?? times.get(fileSlot) ?? null,
      note: e.note,
    };
  });
  return withMalasByDay(rows);
};

/** The rows of a validated [backup]; practices, slots and entries get the ids they would get in an empty database. */
export const toData = (backup: BackupFile): Data => {
  const data: Data = { practices: [], slots: [], entries: [] };
  let nextSlotId = 1;
  backup.practices.forEach((p, index) => {
    const practiceId = index + 1;
    const slotIds = new Map<number, number>();
    for (const slot of p.slots) {
      slotIds.set(slot.id, nextSlotId);
      data.slots.push({ id: nextSlotId, practiceId, minuteOfDay: slot.minuteOfDay, enabled: slot.enabled });
      nextSlotId += 1;
    }
    data.practices.push(practiceRow(p, practiceId));
    data.entries.push(...entryRows(p, practiceId, slotIds));
  });
  return data;
};

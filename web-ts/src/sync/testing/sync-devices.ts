// The devices of the sync tests, as SyncDevices.kt has them: two or more whole apps (a database each, its settings and
// its sync tables) that tell each other what they have, without the relay between them. The steps of the Kotlin `Device`
// are these methods, with the writers the page uses. A device has its own clock, which moves only when it is used
// (`pass`), as the Kotlin `FakeTime` does.
import { parseAndValidate, buildBackup, serialize } from "../../data/backup";
import type { Db } from "../../data/db";
import { addMantraMalas, answerInApp, countMantra, setDayMalas, stepBackMantra } from "../../data/entries";
import { type Env, reconcile, OCCURRENCE } from "../../data/planner";
import { createPractice, editPractice, type NewPractice, type SlotInput } from "../../data/practices";
import { createDefaultPractice, createPreset, type PresetId } from "../../data/presets";
import {
  allPractices,
  allSyncItems,
  deleteSyncItems,
  entriesOfPractice,
  entriesOfDay,
  slotsOfPractice,
  saveSyncItems,
  unresolvedOccurrences,
  updatePractice,
  type SyncItemRow,
} from "../../data/queries";
import type { EntryRow, PracticeRow, SlotRow } from "../../data/rows";
import { restoreBackup } from "../../data/restore";
import { loadData } from "../../data/store";
import { MANTRAS_PER_MALA } from "../../domain/stats";
import type { LocalDate, PracticeType } from "../../domain/model";
import { createSittingWait, fireDue } from "../../pwa/fire-due";
import { GENERAL_SCOPE, readPrayers, setPrayerChoices, setPrayerWording, type PrayerStorage } from "../prayers";
import { setupKeyOf } from "../instants";
import type { SyncState } from "../items";
import { type Clock, type TestDevice, createDevice, meet as meetDevices } from "./device";
import { FakeRelay } from "./fake-relay";
import { DEFAULT_SETUP, overSetup, type SetupChoices, type SittingSetup, type SittingText } from "../../ui/sitting/sitting-types";
import { parseOwnSetups } from "../../ui/sitting/sitting-settings";

/** The day of the tests, as Kotlin's TODAY (`LocalDate(2026, 12, 23)`). */
export const TODAY: LocalDate = '2026-12-23';

/** The minute of the day of a clock time, as `LocalTime(hour, minute)` is in Kotlin. */
export const at = (hour: number, minute = 0): number => hour * 60 + minute;

/** The milliseconds of a minute of TODAY, in the local zone (the zone the planner reads the days in). */
const msOf = (minute: number): number => {
  const [year, month, day] = TODAY.split('-').map(Number);
  return new Date(year!, month! - 1, day!, Math.floor(minute / 60), minute % 60).getTime();
};

/** Plain JSON with the keys in order, so that two devices' rows of the same thing are the same text. */
const stable = (value: unknown): string =>
  JSON.stringify(value, (_key, v: unknown) =>
    v && typeof v === 'object' && !Array.isArray(v)
      ? Object.fromEntries(Object.entries(v as Record<string, unknown>).sort(([a], [b]) => (a < b ? -1 : 1)))
      : v,
  );


/** One device of a test: what the Kotlin `Device` does, with the same steps. */
export class Device {
  constructor(
    readonly raw: TestDevice,
    private readonly clock: Clock,
    private readonly shared: Clock,
  ) {}

  get name(): string {
    return this.raw.name;
  }
  get db(): Db {
    return this.raw.db;
  }
  get env(): Env {
    return this.raw.env;
  }
  /** The prayers of this device: its own settings, which the sync reads and writes. */
  get prayers(): PrayerStorage {
    return this.raw.store;
  }

  /** As the Kotlin `pass()`: this device's clock moves on by a moment, from the one of the group. */
  pass(): void {
    this.shared.now += 7;
    this.clock.now = this.shared.now;
  }

  read(): Promise<SyncState> {
    return this.raw.tables.read(this.name);
  }

  /** Whoever begins to sync has no past (`syncTables.forget()`). */
  forget(): Promise<void> {
    return this.raw.tables.forget();
  }

  receive(theirs: SyncState): Promise<SyncState> {
    return this.raw.tables.receive(theirs, this.name);
  }

  practices(): Promise<PracticeRow[]> {
    return allPractices(this.db.exec);
  }

  entries(practiceId: number): Promise<EntryRow[]> {
    return entriesOfPractice(this.db.exec, practiceId);
  }

  slots(practiceId: number): Promise<SlotRow[]> {
    return slotsOfPractice(this.db.exec, practiceId);
  }

  /** Adds a practice with reminder times (minutes of the day) and, for a counted one, the malas from before the app. */
  async add(name: string, times: number[] = [], type: PracticeType = 'TIMED', offset = 0): Promise<number> {
    this.pass();
    return createPractice(this.db, this.env, practiceOf(name, type), times.map(slotInput), offset);
  }

  /** As at the first start of a former version, which came with it. */
  async addDefault(): Promise<void> {
    this.pass();
    await createDefaultPractice(this.db, this.env, 'hu');
    await this.read();
  }

  /** Adds a ready-made practice, as the presets of the app do. */
  async addPreset(id: PresetId): Promise<void> {
    await createPreset(this.db, this.env, id, 'hu');
  }

  async rename(name: string): Promise<void> {
    this.pass();
    const first = (await this.practices())[0]!;
    await this.db.transaction((exec) => updatePractice(exec, { ...first, name }));
    await this.read();
  }

  async setMantraGoal(mantras: number | null): Promise<void> {
    this.pass();
    const only = await this.single();
    await this.db.transaction((exec) => updatePractice(exec, { ...only, mantraGoal: mantras }));
    await this.read();
  }

  /** Adds [number] malas to the counted practice on [date]. */
  async malas(number: number, date: LocalDate = TODAY): Promise<void> {
    this.pass();
    await addMantraMalas(this.db, this.env, await this.mantraId(), date, number);
    await this.read();
  }

  /** Makes the malas of [date] [total]. */
  async setDay(total: number, date: LocalDate = TODAY): Promise<void> {
    this.pass();
    await setDayMalas(this.db, this.env, await this.mantraId(), date, total);
    await this.read();
  }

  /** The malas said on [date] for the counted practice. */
  async malasOf(date: LocalDate): Promise<number> {
    const rows = await entriesOfDay(this.db.exec, await this.mantraId(), date);
    return rows.reduce((sum, e) => sum + (e.value ?? 0), 0);
  }

  /** Answers the first reminder time of the first practice with [malas]. */
  async answer(malas: number): Promise<void> {
    this.pass();
    const practice = (await this.practices())[0]!.id;
    const slot = (await this.slots(practice))[0]!.id;
    await answerInApp(this.db, this.env, { practiceId: practice, date: TODAY, slotId: slot, status: 'COMPLETED', value: malas });
    await this.read();
  }

  /** Counts [number] mantras one at a time (or takes them back when negative), as the app does: it looks now and then. */
  async mantras(number: number): Promise<void> {
    const practice = await this.mantraId();
    for (let i = 0; i < Math.abs(number); i++) {
      this.pass();
      if (number > 0) await countMantra(this.db, this.env, practice, TODAY);
      else await stepBackMantra(this.db, this.env, practice, TODAY);
      // The app looks every second.
      if (i % 20 === 0) await this.read();
    }
    await this.read();
  }

  async mantraCount(): Promise<number> {
    return (await this.total()) * MANTRAS_PER_MALA + (await this.loose());
  }

  async loose(): Promise<number> {
    return (await this.practices()).reduce((sum, p) => sum + p.looseMantras, 0);
  }

  /** The malas from before the app, as the editor saves them (`null` when the field was left alone). */
  async setEarlier(malas: number | null): Promise<void> {
    this.pass();
    const row = await this.counted();
    const slots = await this.slots(row.id);
    await editPractice(
      this.db,
      this.env,
      {
        id: row.id,
        name: row.name,
        colorArgb: row.colorArgb,
        notes: row.notes,
        practiceType: row.practiceType,
        dailyGoal: row.dailyGoal,
        mantraGoal: row.mantraGoal,
        weeklyGoal: row.weeklyGoal,
      },
      slots.map((s) => ({ id: s.id, minuteOfDay: s.minuteOfDay, enabled: s.enabled })),
      malas,
    );
    await this.read();
  }

  /**
   * Sets the total without touching the days, as former versions did: the malas before the app take the difference, and
   * the single mantras go.
   */
  async setTotal(malas: number): Promise<void> {
    this.pass();
    const row = await this.single();
    const current = await this.total();
    await this.db.transaction((exec) =>
      updatePractice(exec, { ...row, looseMantras: 0, malaOffset: row.malaOffset + malas - current }),
    );
    await this.read();
  }

  /**
   * Makes the journal and the table what a version that synced single mantras left: [mantras] of each source, which
   * [filled] some of the malas of today.
   */
  async haveFormerCounts(mantras: Record<string, number>, filled: number): Promise<void> {
    await this.db.transaction(async (exec) => {
      const items = await allSyncItems(exec);
      const practice = items.find((i) => i.kind === 'PRACTICE')!.practice;
      const day = items.find((i) => i.kind === 'DAY' && i.uid === `${TODAY}/device0`);
      const row = (kind: string, uid: string, content: string): SyncItemRow => ({
        kind,
        practice,
        uid,
        atEpochMs: 0,
        content,
        aliasOf: null,
        localId: null,
      });
      await deleteSyncItems(exec, items.filter((i) => i.kind === 'ORIGIN'));
      await saveSyncItems(
        exec,
        Object.entries(mantras).map(([source, n]) => row('LOOSE', source, `{"type":"amount","amount":${n}}`)),
      );
      await saveSyncItems(
        exec,
        Array.from({ length: filled }, (_, i) =>
          row(
            'FILLED',
            String(i),
            `{"type":"entry","date":"${TODAY}","status":"COMPLETED","value":1,"answeredAt":"${TODAY}T00:00:00Z","source":"IN_APP"}`,
          ),
        ),
      );
      if (day) {
        const malas = Number(/\d+/.exec(day.content ?? '')?.[0] ?? 0);
        await saveSyncItems(exec, [{ ...day, content: `{"type":"amount","amount":${malas - filled}}` }]);
      }
      const total = Object.values(mantras).reduce((sum, n) => sum + n, 0);
      const broken = Math.min(0, Math.floor(total / MANTRAS_PER_MALA));
      const practices = await allPractices(exec);
      if (practices.length !== 1) throw new Error(`${practices.length} practices, not one`);
      const only = practices[0]!;
      await updatePractice(exec, {
        ...only,
        looseMantras: ((total % MANTRAS_PER_MALA) + MANTRAS_PER_MALA) % MANTRAS_PER_MALA,
        malaOffset: only.malaOffset + broken,
      });
    });
  }

  /** The app looks at the reminders now, or at [minute]: the due ones fire, as on the page. */
  async tick(minute?: number): Promise<void> {
    if (minute !== undefined) this.clock.now = msOf(minute);
    await reconcile(this.db, this.env);
    // No sitting runs in these tests, so no reminder waits for one.
    await fireDue(this.db, this.clock.now, false, createSittingWait(() => false));
  }

  /** The names of the practices whose reminders are on the screen: fired, and not answered. */
  async shown(): Promise<string[]> {
    const names = new Map((await this.practices()).map((p) => [p.id, p.name]));
    return (await unresolvedOccurrences(this.db.exec))
      .filter((o) => o.state === OCCURRENCE.FIRED)
      .sort((a, b) => a.scheduledAtEpochMs - b.scheduledAtEpochMs)
      .map((o) => names.get(o.practiceId) ?? 'Tawa');
  }

  /** The backup of this device, as text. */
  async export(): Promise<string> {
    const data = await loadData(this.db);
    return serialize(buildBackup(data, {}, this.clock.now));
  }

  /** Replaces the data with [text], as an import does; the sync takes the change over. */
  async import(text: string): Promise<void> {
    this.pass();
    await restoreBackup(this.db, this.env, parseAndValidate(text));
    await this.read();
  }

  /** Everything but the ids of the rows and the single mantras, which are of this device only. */
  async dump(): Promise<string[]> {
    const out: string[] = [];
    for (const practice of await this.practices()) {
      const slots = await this.slots(practice.id);
      const minutes = new Map(slots.map((s) => [s.id, s.minuteOfDay]));
      const entries = (await this.entries(practice.id))
        .map((e) => stable([{ ...e, practiceId: 0, slotId: 0 }, minutes.get(e.slotId) ?? null]))
        .sort();
      out.push(
        [
          stable({ ...practice, id: 0, looseMantras: 0 }),
          stable([...slots].sort((a, b) => a.minuteOfDay - b.minuteOfDay).map((s) => ({ ...s, id: 0, practiceId: 0 }))),
          stable(entries),
        ].join('\n'),
      );
    }
    return out.sort();
  }

  /** The sum of the malas of every practice: the offset from before the app and the ones said in the days. */
  async total(): Promise<number> {
    let sum = 0;
    for (const practice of await this.practices()) {
      const entries = await this.entries(practice.id);
      sum += practice.malaOffset + entries.reduce((s, e) => s + (e.value ?? 0), 0);
    }
    return sum;
  }

  /** The setup key of the one practice, as the sitting settings name it. */
  async setupKey(): Promise<string> {
    return setupKeyOf((await this.single()).createdAt);
  }

  /** The prayers: what a sitting of [scope] shows (`GENERAL_SCOPE` for the general one, else a setup key). */
  async changeChoices(scope: string | null, choices: { opening?: boolean | null; dedication?: boolean | null }): Promise<void> {
    setPrayerChoices(this.prayers, scope ?? GENERAL_SCOPE, choices);
  }

  async setWording(text: SittingText, wording: string | null): Promise<void> {
    setPrayerWording(this.prayers, text, wording);
  }

  /** The wording the owner keeps of [text], if any. */
  wordingOf(text: SittingText): string | undefined {
    return readPrayers(this.prayers).wordings[text];
  }

  /** The setup of a sitting of the practice with [key] (SittingSetup.of): its own choices over the general ones. */
  setupOf(key: string): SittingSetup {
    const prayers = readPrayers(this.prayers);
    const shownIn = (scope: string, text: SittingText) => prayers.switches.find((p) => p.scope === scope && p.text === text)?.isShown;
    const general: SittingSetup = {
      ...DEFAULT_SETUP,
      opening: shownIn(GENERAL_SCOPE, 'OPENING') ?? DEFAULT_SETUP.opening,
      dedication: shownIn(GENERAL_SCOPE, 'DEDICATION') ?? DEFAULT_SETUP.dedication,
    };
    const own = parseOwnSetups(this.prayers.getString('sitting_practice_setups'));
    const choices: SetupChoices | undefined = own[key];
    return overSetup(general, choices);
  }

  /** The malas of the counted practice, which must be one. */
  private async mantraId(): Promise<number> {
    return (await this.counted()).id;
  }

  /** The first counted practice (`mantra()` of the Kotlin device). */
  private async counted(): Promise<PracticeRow> {
    return (await this.practices()).find((p) => p.practiceType === 'COUNT')!;
  }

  /** The one practice of the device. */
  private async single(): Promise<PracticeRow> {
    const all = await this.practices();
    if (all.length !== 1) throw new Error(`${all.length} practices, not one`);
    return all[0]!;
  }
}

const practiceOf = (name: string, type: PracticeType): NewPractice => ({
  name,
  colorArgb: 0xff00796b | 0, // the Kotlin 0xFF00796B.toInt()
  notes: null,
  timerMinutes: 5,
  practiceType: type,
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
});

const slotInput = (minute: number): SlotInput => ({ id: 0, minuteOfDay: minute, enabled: true });

/**
 * Makes [size] devices named `device0`, `device1`, ..., with the clock of the test (9:00 at the start), and gives them to
 * [block]. Nothing is shared between them until they meet.
 */
export const group = async <T>(size: number, block: (devices: Device[]) => Promise<T>): Promise<T> => {
  const relay = new FakeRelay();
  const shared: Clock = { now: msOf(at(9)) };
  const devices: Device[] = [];
  for (let i = 0; i < size; i++) {
    const clock: Clock = { now: shared.now };
    devices.push(new Device(await createDevice(`device${i}`, relay, clock), clock, shared));
  }
  return block(devices);
};

/** As over the relay: all say what they have, and answer until they know the same. */
export const meet = (...devices: Device[]): Promise<void> => meetDevices(devices.map((d) => d.raw));


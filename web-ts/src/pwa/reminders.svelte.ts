// The reminders of the page, as WebReminders.kt has them: the occurrences that are due are fired (the sound, a notification
// when the page is not in use, or the snackbar when it is), the come-back reminder after some missed days, and the plan of
// the reminders for the service worker and the relay (push.svelte.ts). The loop (reminder-loop.ts) makes the plan at the
// start, on return to the page, hourly and at a day change; the timers are alarms.ts. This module also looks now and then,
// because a browser holds back the timers of a page in the background.
import { dbStatus, write } from '../data/app-db.svelte';
import { addDays, localClock } from '../domain/dates';
import { pushTimes } from '../domain/reminders';
import { allPractices, allSlots, entriesBetween } from '../data/queries';
import { getString, setString } from '../data/settings';
import { env } from '../ui/env';
import { t } from '../ui/i18n.svelte';
import { comeBackDays } from '../ui/settings/settings-store';
import { playSound } from '../ui/sitting/sitting-sound';
import { sittingView } from '../ui/sitting/sitting.svelte';
import { showMessage } from '../ui/snackbar.svelte';
import { alarms, setOnDue } from './alarms';
import { shouldNotify } from './notice-rules';
import { planFor, PUSH_DAYS, timesOf, type PlanReminder } from './push-rules';
import { push, updatePush } from './push.svelte';
import { showNotification } from './notify.svelte';
import { COME_BACK_DEFAULT_MINUTE, comeBackDue, type ComeBackState } from './reminder-rules';
import { gongOn, remindersPaused } from './reminder-settings';
import { createSittingWait, type Fired } from './fire-due';
import { loopTick, type PlanMark } from './reminder-loop';
import { upcomingReminders } from './upcoming';

/** The day the come-back reminder last sounded. */
const COME_BACK_SOUNDED_KEY = 'come_back_sounded';
/** The reminders that came due during a sitting, kept across a reload of the page. */
const HELD_KEY = 'tawa.reminders.held';

/** How often the reminders are looked at while the page is open. */
const LOOK_EVERY_MS = 30_000;
/** How long an app just started waits before the come-back reminder may sound (the sync brings in what was done elsewhere). */
const SETTLE_MS = 60_000;
const startedAt = Date.now();

/** The come-back reminder on screen, as its notice shows it. */
export const comeBack = $state({ shown: false });

export const dismissComeBack = (): void => {
  comeBack.shown = false;
};

const loadHeld = (): number[] => {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(HELD_KEY) ?? '[]');
    return Array.isArray(value) ? value.filter((id): id is number => typeof id === 'number') : [];
  } catch {
    return [];
  }
};

const saveHeld = (ids: number[]): void => {
  try {
    localStorage.setItem(HELD_KEY, JSON.stringify(ids));
  } catch {
    // No room in the browser: the held reminders are only kept until the page is closed.
  }
};

/** The sitting as the reminders see it: while one runs, the reminders that come due wait for its end. */
const sittingWait = createSittingWait(() => sittingView.sitting !== null, loadHeld(), saveHeld);

/** The plan last made, and whether the next round must make it again (on return to the page). */
let planMark: PlanMark | null = null;
let forcePlan = false;

/** The reminder itself: the sound, and the notice on the page or a notification when the page is not in use. */
const announce = (id: number, name: string): void => {
  const text = t('web_notification_reminder');
  if (gongOn()) playSound('SMALL_BOWL');
  const inUse = !shouldNotify({ visible: document.visibilityState === 'visible', focused: document.hasFocus() });
  if (inUse) showMessage(`${name}: ${text}`);
  else showNotification(name, text, `tawa-reminder-${id}`);
};

let checking = false;
let again = false;

/**
 * Makes the plan when it is due, fires the reminders that are due, and checks the come-back reminder. Calls that overlap
 * are run again after.
 */
export const checkReminders = async (): Promise<void> => {
  if (dbStatus() !== 'ready') return;
  if (checking) {
    again = true;
    return;
  }
  checking = true;
  try {
    const nowMs = Date.now();
    const paused = remindersPaused();
    const force = forcePlan;
    forcePlan = false;
    const round = await write((db) => loopTick(db, env, sittingWait, paused, planMark, nowMs, force));
    planMark = round.plan;
    const fired: Fired[] = round.fired;
    for (const { occurrence, name, posted } of fired) {
      void alarms.cancel(occurrence.id);
      if (posted) announce(occurrence.id, name);
    }
    if (fired.length > 0) await refreshPush();
    if (!paused) await checkComeBack(nowMs);
  } catch (failure) {
    console.error(failure);
  } finally {
    checking = false;
    if (again) {
      again = false;
      void checkReminders();
    }
  }
};

/** The come-back reminder: once after the days missed, when nothing was done and it is its time. */
const checkComeBack = async (nowMs: number): Promise<void> => {
  if (comeBack.shown || sittingView.active || nowMs - startedAt < SETTLE_MS) return;
  const afterDays = comeBackDays();
  if (afterDays === null) return;
  const clock = localClock(nowMs);
  const state = await write((db) =>
    db.transaction(async (exec): Promise<ComeBackState> => {
      const practices = (await allPractices(exec)).filter((p) => !p.archived);
      const [last] = await exec("SELECT MAX(date) AS last FROM entries WHERE status = 'COMPLETED' OR slotId < 0");
      const slots = await exec(
        'SELECT minuteOfDay FROM reminder_slots WHERE enabled = 1 AND practiceId IN (SELECT id FROM practices WHERE archived = 0)',
      );
      const minutes = slots.map((row) => Number(row.minuteOfDay));
      return {
        afterDays,
        lastDone: typeof last?.last === 'string' ? last.last : null,
        lastSounded: getString(COME_BACK_SOUNDED_KEY),
        hasPractice: practices.length > 0,
        minute: minutes.length > 0 ? Math.min(...minutes) : COME_BACK_DEFAULT_MINUTE,
      };
    }),
  );
  if (!comeBackDue(state, clock)) return;
  comeBack.shown = true;
  if (gongOn()) playSound('SMALL_BOWL');
  showNotification('Tawa', t('come_back_message'), 'tawa-come-back');
  setString(COME_BACK_SOUNDED_KEY, clock.date);
};

/**
 * The plan of the reminders for the service worker and the times for the relay, when Web Push is on: the reminders of the
 * next PUSH_DAYS, none while they are paused (upcoming.ts).
 */
export const refreshPush = async (): Promise<void> => {
  if (dbStatus() !== 'ready' || !push.on) return;
  try {
    const nowMs = Date.now();
    const paused = remindersPaused();
    const data = await write((db) =>
      db.transaction(async (exec) => {
        const today = localClock(nowMs).date;
        return {
          practices: await allPractices(exec),
          slots: await allSlots(exec),
          entries: await entriesBetween(exec, today, addDays(today, PUSH_DAYS - 1)),
        };
      }),
    );
    const reminders: PlanReminder[] = upcomingReminders(data, nowMs, PUSH_DAYS, paused).map((r) => ({
      at: r.at,
      name: r.name,
    }));
    updatePush(planFor(t('web_notification_reminder'), reminders), pushTimes(timesOf(reminders)));
  } catch (failure) {
    console.error(failure);
  }
};

/** On return to the page: the plan is made again at once, then the reminders are looked at. */
const resume = async (): Promise<void> => {
  if (dbStatus() !== 'ready') return;
  forcePlan = true;
  await checkReminders();
  await refreshPush();
};

let started = false;

/** Starts the reminders once the database is open: the timers, the looks, and the plan at the start and on return. */
export const startReminders = (): void => {
  if (started) return;
  started = true;
  setOnDue(() => void checkReminders());
  setInterval(() => {
    void checkReminders();
    void refreshPush();
  }, LOOK_EVERY_MS);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') void resume();
  });
  void resume();
};

// The reminders of the page, as WebReminders.kt has them: the occurrences that are due are fired (the sound, a notification
// when the page is not in use, or the snackbar when it is), the come-back reminder after some missed days, and the plan of
// the reminders for the service worker and the relay (push.svelte.ts). The timers are alarms.ts; this module also looks
// now and then, because a browser holds back the timers of a page in the background. Reconciled at the start and whenever
// the page comes back to the front.
import { dbStatus, write } from '../data/app-db.svelte';
import { OCCURRENCE, reconcile } from '../data/planner';
import { allPractices, findPractice, unresolvedOccurrences, upsertOccurrence, type OccurrenceRow } from '../data/queries';
import { getBoolean, getString, setString } from '../data/settings';
import { localClock } from '../domain/dates';
import { pushTimes } from '../domain/reminders';
import { env } from '../ui/env';
import { t } from '../ui/i18n.svelte';
import { comeBackDays } from '../ui/settings/settings-store';
import { playSound } from '../ui/sitting/sitting-sound';
import { sittingView } from '../ui/sitting/sitting.svelte';
import { showMessage } from '../ui/snackbar.svelte';
import { alarms, setOnDue } from './alarms';
import { shouldNotify } from './notice-rules';
import { planFor, timesOf, type PlanReminder } from './push-rules';
import { push, PUSH_HORIZON_MS, updatePush } from './push.svelte';
import { showNotification } from './notify.svelte';
import {
  COME_BACK_DEFAULT_MINUTE,
  comeBackDue,
  dueOccurrences,
  upcomingOccurrences,
  type ComeBackState,
} from './reminder-rules';

/** The stored switches of the reminders, the same keys as the released web app (WebSettings.kt). */
const PAUSED_KEY = 'windows_reminders_paused';
const GONG_KEY = 'windows_reminder_gong';
/** The day the come-back reminder last sounded. */
const COME_BACK_SOUNDED_KEY = 'come_back_sounded';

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

const gongOn = (): boolean => getBoolean(GONG_KEY) !== false;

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

/** Fires the occurrences that are due, and checks the come-back reminder. Calls that overlap are run again after. */
export const checkReminders = async (): Promise<void> => {
  if (dbStatus() !== 'ready') return;
  if (checking) {
    again = true;
    return;
  }
  checking = true;
  try {
    const nowMs = Date.now();
    const paused = getBoolean(PAUSED_KEY) === true;
    const fired = await write((db) =>
      db.transaction(async (exec) => {
        const due = dueOccurrences(await unresolvedOccurrences(exec), nowMs, paused);
        const result: { occurrence: OccurrenceRow; name: string }[] = [];
        for (const occurrence of due) {
          await upsertOccurrence(exec, { ...occurrence, state: OCCURRENCE.FIRED, notifiedAtEpochMs: nowMs });
          const practice = await findPractice(exec, occurrence.practiceId);
          result.push({ occurrence, name: practice?.name ?? 'Tawa' });
        }
        return result;
      }),
    );
    for (const { occurrence, name } of fired) {
      void alarms.cancel(occurrence.id);
      announce(occurrence.id, name);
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

/** The plan of the reminders for the service worker and the times for the relay, when Web Push is on. */
export const refreshPush = async (): Promise<void> => {
  if (dbStatus() !== 'ready' || !push.on) return;
  try {
    const nowMs = Date.now();
    const reminders: PlanReminder[] = await write((db) =>
      db.transaction(async (exec) => {
        const names = new Map((await allPractices(exec)).map((p) => [p.id, p.name] as const));
        return upcomingOccurrences(await unresolvedOccurrences(exec), nowMs)
          .filter((o) => o.scheduledAtEpochMs <= nowMs + PUSH_HORIZON_MS)
          .map((o) => ({ at: o.scheduledAtEpochMs, name: names.get(o.practiceId) ?? 'Tawa' }));
      }),
    );
    updatePush(planFor(t('web_notification_reminder'), reminders), pushTimes(timesOf(reminders)));
  } catch (failure) {
    console.error(failure);
  }
};

/** Brings the armed timers and the due occurrences up to date with the clock, and the push plan too. */
const resume = async (): Promise<void> => {
  if (dbStatus() !== 'ready') return;
  try {
    await write((db) => reconcile(db, env));
  } catch (failure) {
    console.error(failure);
  }
  await checkReminders();
  await refreshPush();
};

let started = false;

/** Starts the reminders once the database is open: the timers, the looks, and the reconcile at the start and on return. */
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

// The running sitting of the page: its state, the loop that looks at the clock, and the ends of it. Port of
// SittingTimer.kt, SittingViewModel.kt and the recorder's settle. Every time is worked out from the wall clock, so a
// phone that slept, or a hidden tab whose timers ran late, is right once the page looks again. One sitting at a time.
import { localClock } from '../../domain/dates';
import { MAX_TIMER_MINUTES, MIN_TIMER_MINUTES } from '../../domain/model';
import { guardLeaving } from '../nav.svelte';
import { showMessage } from '../snackbar.svelte';
import { t } from '../i18n.svelte';
import { keepScreenOnForSitting, sleepInBackground } from './sitting-device';
import { signal as signalCue, unlockAudio } from './sitting-sound';
import { isSittingShown, textAtEnd } from './sitting-shown';
import { clearInterruptedIf, clearRunningIf, recoverAbandonedSitting, loadInterrupted, loadRunning, saveInterrupted, saveRunning, signAlive, type SittingStorage } from './sitting-disk';
import { loadUnassigned, saveUnassigned } from './sitting-unassigned';
import { showNotification } from '../../pwa/notify.svelte';
import { FREE_SETUP_KEY, freeMinutesOf, readGeneralSetup, readOwnSetups, readWordings, rememberFreeMinutes, setupFor } from './sitting-settings';
import { countInStopped, readPractice, recordEnded, writeMinutes, writeNote } from './sitting-record';
import {
  MILLIS_PER_MINUTE,
  interruptedAt,
  isDedicationDue,
  isMarkTimely,
  isSittingOver,
  leftAt,
  marksDue,
  pauseSitting,
  resumeSitting,
  sittingMarks,
} from './timing';
import {
  type Sitting,
  type SittingOutcome,
  type SittingPlan,
  type SittingSetup,
  type SittingSlot,
  type SittingText,
  cueOf,
} from './sitting-types';

/** How often the loop looks at the clock, and how often a sign of the page is kept while a sitting runs. */
const LOOK_EVERY_MILLIS = 250;
const SIGN_EVERY_MILLIS = 2000;

const state = $state({
  sitting: null as Sitting | null,
  outcome: null as SittingOutcome | null,
  openText: null as SittingText | null,
  /** The sitting has ended and is being recorded: it is gone from `sitting`, its outcome not yet set. */
  settling: false,
  now: Date.now(),
  /** The sittings whose practice was deleted, oldest first: each waits for the owner to say which practice it was. */
  unassigned: [] as Sitting[],
});

/** The sitting stopped early that can still be counted in; kept until its outcome is closed. */
let stopped: Sitting | null = null;
let lastLook = 0;
let lastSign = 0;
let loopRunning = false;
let dedicationShown = false;
let restored = false;
let stopGuard: (() => void) | null = null;

const storage = (): SittingStorage | null => (typeof localStorage === 'undefined' ? null : localStorage);

/** What the screens read of the sitting: its state, and the clock it is shown at. */
export const sittingView = {
  get sitting(): Sitting | null {
    return state.sitting;
  },
  get outcome(): SittingOutcome | null {
    return state.outcome;
  },
  get openText(): SittingText | null {
    return state.openText;
  },
  get now(): number {
    return state.now;
  },
  /** The sittings that wait for the owner to say which practice they belonged to; the first one is asked about. */
  get unassigned(): readonly Sitting[] {
    return state.unassigned;
  },
  /** Whether the sitting screen is shown: a sitting runs, or its outcome is still on the screen. */
  get active(): boolean {
    return isSittingShown(state);
  },
};

/** The text of the sitting: the owner's own wording, or the traditional one. */
export const textOf = (text: SittingText): string => {
  const own = readWordings()[text];
  return own ?? t(text === 'OPENING' ? 'sitting_opening_default' : 'sitting_dedication_default');
};

const persist = (now: number): void => {
  const store = storage();
  if (store) saveRunning(store, state.sitting ? $state.snapshot(state.sitting) : null, now);
};

/** Blocks Back while a sitting runs, and while its outcome is shown Back closes that screen (see `nav.svelte.ts`). */
const updateGuard = (): void => {
  const busy = isSittingShown(state);
  if (busy && stopGuard === null) {
    stopGuard = guardLeaving(leaveBlocked);
  } else if (!busy && stopGuard !== null) {
    stopGuard();
    stopGuard = null;
  }
};

const leaveBlocked = (): boolean => {
  if (state.sitting !== null) {
    showMessage(t('web_sitting_leave_blocked'));
    return false;
  }
  if (state.outcome !== null) {
    closeOutcome();
    return false;
  }
  return true;
};

const startLoop = (): void => {
  if (loopRunning) return;
  loopRunning = true;
  void (async () => {
    try {
      while (state.sitting !== null) {
        look(Date.now());
        await sleepInBackground(LOOK_EVERY_MILLIS);
      }
    } finally {
      loopRunning = false;
    }
  })();
};

/** Looks at the clock: the gongs that came due, the dedication in the last minute, and the end. */
const look = (now: number): void => {
  state.now = now;
  const sitting = state.sitting;
  if (!sitting) return;
  if (sitting.pausedAt === null) {
    for (const due of marksDue(sitting.marks, lastLook, now)) {
      if (isMarkTimely(due, now)) signalCue(cueOf(sitting.setup, 'INTERVAL'));
    }
    if (!dedicationShown && isDedicationDue(leftAt(sitting, now), sitting.minutes, sitting.setup.dedication)) {
      dedicationShown = true;
      state.openText = 'DEDICATION';
    }
    lastLook = now;
    if (isSittingOver(sitting, now)) {
      void end(sitting);
      return;
    }
  } else {
    lastLook = now;
  }
  if (now - lastSign >= SIGN_EVERY_MILLIS) {
    lastSign = now;
    const store = storage();
    if (store) signAlive(store, now);
  }
};

/** Leaves the closing prayer over the ended sitting, as `textAtEnd` says. */
const leaveTextAtEnd = (sitting: Sitting): void => {
  state.openText = textAtEnd({ open: state.openText, dedicationShown, hasDedication: sitting.setup.dedication });
  dedicationShown = true;
};

/** The sitting ended: its end is signalled and recorded, and its outcome is shown. The disk keeps it until it is. */
const end = async (sitting: Sitting): Promise<void> => {
  // Set in the same step as the end: the screen stays up until the outcome is set (see `isSittingShown`).
  state.settling = true;
  state.sitting = null;
  leaveTextAtEnd(sitting);
  keepScreenOnForSitting(false);
  signalCue(cueOf(sitting.setup, 'END'));
  // Shown only while the page is not the one in use.
  showNotification(sitting.name ?? 'Tawa', t('web_notification_sitting_end'), `tawa-sitting-${sitting.startAt}`);
  const store = storage();
  let settled = false;
  try {
    settled = await place(sitting);
  } finally {
    state.settling = false;
  }
  // Kept on the disk until it is recorded: a failure leaves it there for the next start.
  if (settled && store) clearRunningIf(store, sitting, Date.now());
  updateGuard();
};

/**
 * Records [sitting] and shows its outcome. Returns whether it is settled: recorded, or nothing to record (a free timer,
 * or a practice that is gone). `false` only when the database refused, and the sitting is then kept for the next start.
 */
const place = async (sitting: Sitting): Promise<boolean> => {
  try {
    if (sitting.isFree || sitting.practiceId === null) {
      state.outcome = outcomeOf(sitting, sitting.practiceId ?? 0, sitting.name ?? '', 0);
      stopped = null;
      updateGuard();
      return true;
    }
    const practice = await readPractice(sitting.practiceId);
    if (!practice) {
      // The practice is gone: the sitting is kept, and the owner is asked which practice it belonged to.
      keepUnassigned(sitting);
      return true;
    }
    const slotId = await recordEnded(sitting, sitting.practiceId);
    state.outcome = outcomeOf(sitting, sitting.practiceId, practice.name, slotId);
    stopped = sitting.interrupted ? sitting : null;
    updateGuard();
    return true;
  } catch (failure) {
    console.error(failure);
    showMessage(t('web_change_failed'));
    return false;
  }
};

/** Keeps a sitting whose practice is gone, until the owner says which practice it belonged to. */
const keepUnassigned = (sitting: Sitting): void => {
  state.unassigned = [...state.unassigned, sitting];
  const store = storage();
  if (store && !saveUnassigned(store, state.unassigned)) showMessage(t('web_sitting_lost'));
};

/**
 * The answer to "which practice was it?" about the first waiting sitting: its practice is recorded on its day, and its
 * outcome is shown. `null` leaves it unrecorded. The sitting is dropped from the waiting ones only once the answer is
 * written, so that a failure leaves it there to ask again.
 */
export const answerUnassigned = async (practiceId: number | null): Promise<void> => {
  const sitting = state.unassigned[0];
  if (!sitting) return;
  if (practiceId !== null) {
    try {
      const slotId = await recordEnded(sitting, practiceId);
      const practice = await readPractice(practiceId);
      state.outcome = outcomeOf(sitting, practiceId, practice?.name ?? '', slotId);
      stopped = sitting.interrupted ? sitting : null;
      updateGuard();
    } catch (failure) {
      console.error(failure);
      showMessage(t('web_change_failed'));
      return;
    }
  }
  state.unassigned = state.unassigned.slice(1);
  const store = storage();
  if (store) saveUnassigned(store, state.unassigned);
};

const outcomeOf = (sitting: Sitting, practiceId: number, name: string, slotId: number): SittingOutcome => ({
  practiceId,
  name,
  date: sitting.date,
  slotId,
  minutes: sitting.minutes,
  interrupted: sitting.interrupted,
  note: null,
  fullMinutes: sitting.interrupted ? (sitting.fullMinutes ?? null) : null,
  overtimeSince: sitting.interrupted ? null : sitting.endAt,
  setup: sitting.setup,
  isFree: sitting.isFree,
});

/** Starts a sitting now, as [plan] says. Does nothing while another runs. */
const start = (plan: SittingPlan): void => {
  if (state.sitting !== null) return;
  const now = Date.now();
  const clock = localClock(now);
  const setup: SittingSetup = plan.setup;
  const sitting: Sitting = {
    endAt: now + plan.minutes * MILLIS_PER_MINUTE,
    startAt: now,
    boot: 0,
    minutes: plan.minutes,
    date: clock.date,
    startMinute: clock.minuteOfDay,
    name: plan.name,
    slot: plan.slot,
    interrupted: false,
    marks: sittingMarks(now, plan.minutes, setup.intervalGong),
    practiceId: plan.practiceId,
    setup,
    isFree: plan.isFree,
    pausedAt: null,
    pausedLeft: null,
  };
  state.outcome = null;
  state.sitting = sitting;
  state.now = now;
  state.openText = setup.opening ? 'OPENING' : null;
  dedicationShown = false;
  lastLook = now;
  lastSign = now;
  persist(now);
  updateGuard();
  signalCue(cueOf(setup, 'START'));
  keepScreenOnForSitting(true);
  startLoop();
};

/** Begins a sitting of a practice (on its page, or from a reminder time of Today); `slot` is that time, if any. */
export const startPracticeSitting = async (practiceId: number, slot: SittingSlot | null = null): Promise<void> => {
  // Within the tap: the browser lets sound play only after one.
  unlockAudio();
  if (state.sitting !== null) return;
  try {
    const practice = await readPractice(practiceId);
    if (!practice) {
      showMessage(t('web_practice_not_found'));
      return;
    }
    const setup = setupFor(practice.createdAt, readGeneralSetup(), readOwnSetups());
    start({
      minutes: practice.timerMinutes,
      name: practice.name,
      practiceId,
      slot,
      setup,
      isFree: false,
    });
  } catch (failure) {
    console.error(failure);
    showMessage(t('web_sitting_start_failed'));
  }
};

/** Begins a sitting of the free timer, [minutes] long, which is recorded nowhere. */
export const startFreeSitting = (minutes: number): void => {
  unlockAudio();
  if (state.sitting !== null) return;
  const clamped = Math.min(Math.max(Math.round(minutes), MIN_TIMER_MINUTES), MAX_TIMER_MINUTES);
  rememberFreeMinutes(clamped);
  start({
    minutes: clamped,
    name: t('timer_open_practice'),
    practiceId: null,
    slot: null,
    setup: setupFor(FREE_SETUP_KEY, readGeneralSetup(), readOwnSetups()),
    isFree: true,
  });
};

/** The length a free sitting starts at: the last one chosen. */
export const freeTimerMinutes = (): number => freeMinutesOf(readOwnSetups());

export const pause = (): void => {
  const sitting = state.sitting;
  if (!sitting || sitting.pausedAt !== null) return;
  const now = Date.now();
  state.sitting = pauseSitting(sitting, now);
  lastLook = now;
  persist(now);
};

export const resume = (): void => {
  const sitting = state.sitting;
  if (!sitting || sitting.pausedAt === null) return;
  const now = Date.now();
  state.sitting = resumeSitting(sitting, now);
  state.now = now;
  lastLook = now;
  persist(now);
};

/** Ends the sitting now: only its whole minutes so far are recorded, and no end signal is given. */
export const stopEarly = async (): Promise<void> => {
  const sitting = state.sitting;
  if (!sitting) return;
  const now = Date.now();
  const cut = interruptedAt(sitting, now);
  state.sitting = null;
  keepScreenOnForSitting(false);
  const store = storage();
  if (!cut) {
    state.openText = null;
    if (store) saveRunning(store, null, now);
    if (!sitting.isFree) showMessage(t('web_sitting_under_minute'));
    updateGuard();
    return;
  }
  leaveTextAtEnd(cut);
  if (store) {
    saveInterrupted(store, cut);
    saveRunning(store, null, now);
  }
  if ((await place(cut)) && store) clearInterruptedIf(store, cut);
};

/** Opens or closes a text of the sitting; one at a time. */
export const toggleText = (text: SittingText): void => {
  state.openText = state.openText === text ? null : text;
};

export const closeOutcome = (): void => {
  state.outcome = null;
  state.openText = null;
  stopped = null;
  updateGuard();
};

/** Keeps the note of the sitting's entry, as typed; an empty one is none. */
export const saveNote = async (text: string): Promise<void> => {
  const outcome = state.outcome;
  if (!outcome || outcome.isFree) return;
  const kept = text.trim();
  await writeNote(outcome.practiceId, outcome.date, outcome.slotId, kept);
  if (state.outcome === outcome) state.outcome = { ...outcome, note: kept === '' ? null : kept };
};

/** Adds the whole minutes sat after the end to the sitting. */
export const addOvertime = async (minutes: number): Promise<void> => {
  const outcome = state.outcome;
  if (!outcome || outcome.overtimeSince === null || minutes < 1) return;
  const total = outcome.minutes + minutes;
  try {
    if (!outcome.isFree) await writeMinutes(outcome.practiceId, outcome.date, outcome.slotId, total);
    if (state.outcome === outcome) state.outcome = { ...outcome, minutes: total, overtimeSince: null };
  } catch (failure) {
    console.error(failure);
    showMessage(t('web_change_failed'));
  }
};

/** "Did you sit it through?" answered with yes: the sitting counts in full. */
export const satThrough = async (): Promise<void> => {
  const full = state.outcome?.fullMinutes;
  if (!full || !stopped) return;
  stopped = { ...stopped, minutes: full };
  await countIn(full);
};

/** Counts a stopped sitting towards the daily goal. */
export const countIn = async (minutes?: number): Promise<void> => {
  const outcome = state.outcome;
  const sitting = stopped;
  if (!outcome || !outcome.interrupted || !sitting || outcome.isFree) return;
  try {
    const slotId = await countInStopped(sitting, outcome.practiceId, outcome.slotId, outcome.note);
    if (state.outcome === outcome) {
      state.outcome = { ...outcome, slotId, minutes: minutes ?? outcome.minutes, interrupted: false, fullMinutes: null };
      stopped = null;
    }
  } catch (failure) {
    console.error(failure);
    showMessage(t('web_change_failed'));
  }
};

/**
 * Called once the data is open: a sitting that was running when its page went away is recorded to its last sign, a
 * running one goes on, and one stopped earlier is recorded now. Only the first call does anything.
 */
export const restoreSitting = (): void => {
  if (restored) return;
  restored = true;
  const store = storage();
  if (!store) return;
  const now = Date.now();
  recoverAbandonedSitting(store, now);
  state.unassigned = loadUnassigned(store);
  const running = loadRunning(store);
  const interrupted = loadInterrupted(store);
  if (running !== null) {
    if (isSittingOver(running, now)) {
      void (async () => {
        if (await place(running)) clearRunningIf(store, running, Date.now());
      })();
    } else {
      state.sitting = running;
      state.now = now;
      lastLook = now;
      lastSign = now;
      dedicationShown = false;
      keepScreenOnForSitting(true);
      updateGuard();
      startLoop();
    }
  }
  if (interrupted !== null) {
    void (async () => {
      if (await place(interrupted)) clearInterruptedIf(store, interrupted);
    })();
  }
};

/** The sittings' own clock and page signs: a sign of the page is kept when it is hidden or closed. */
if (typeof window !== 'undefined') {
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') {
      const store = storage();
      if (store) signAlive(store, Date.now());
    } else {
      look(Date.now());
    }
  });
  window.addEventListener('pagehide', () => {
    const store = storage();
    if (store) signAlive(store, Date.now());
  });
}

// The alarms of the reminders on the web: an in-page timer for each armed occurrence. A timer only asks the reminder check
// to look (reminders.svelte.ts), which fires what is due; the check also runs now and then, because a browser holds back
// the timers of a page in the background. Nothing here touches the database.
import type { Alarms } from '../data/planner';
import { timerDelay } from './reminder-rules';

const timers = new Map<number, ReturnType<typeof setTimeout>>();
let onDue: () => void = () => {};

/** Set once the reminders start: what a timer that is due calls. */
export const setOnDue = (handler: () => void): void => {
  onDue = handler;
};

const cancelTimer = (id: number): void => {
  const timer = timers.get(id);
  if (timer !== undefined) clearTimeout(timer);
  timers.delete(id);
};

export const alarms: Alarms = {
  async schedule(id, atEpochMs) {
    cancelTimer(id);
    timers.set(
      id,
      setTimeout(() => {
        timers.delete(id);
        onDue();
      }, timerDelay(atEpochMs, Date.now())),
    );
    // A timer in the page is exact enough: the check runs when it is due, not later than the next look.
    return true;
  },
  async cancel(id) {
    cancelTimer(id);
  },
};

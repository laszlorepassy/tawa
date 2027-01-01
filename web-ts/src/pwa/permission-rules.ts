// The decisions of the permission dialogs over the app (PwaNotices): which offer is due, and what is left after an attempt
// to get a permission. Pure: the browser's answers and the module state are read in push.svelte.ts, notify.svelte.ts and
// folder-backup.svelte.ts, which use these rules.
import { notificationOfferDue } from './notice-rules';

/**
 * Runs an attempt to get a permission: the browser's prompt, a push subscription, the folder. Whatever its answer or its
 * failure, the browser's state is read again and the offer is put off for this visit, so the dialog goes away. A refusal
 * or a failure is also told to the user through `failed`. Resolves to whether the attempt succeeded.
 *
 * `attempt` is called at once (not after a wait), so that the browser sees the click that started it.
 */
export const settleAttempt = async (
  attempt: () => Promise<boolean>,
  after: { refresh?: () => void; putOff: () => void; failed: () => void },
): Promise<boolean> => {
  let ok = false;
  try {
    ok = await attempt();
  } catch {
    ok = false;
  }
  after.refresh?.();
  after.putOff();
  if (!ok) after.failed();
  return ok;
};

/**
 * The reminders while the app is closed are turned on without a question once the notifications are allowed: there is a
 * reminder to tell of, they are not on yet, the user did not turn them off, and no attempt was made in this visit.
 */
export const pushAutoDue = (state: {
  hasReminder: boolean;
  on: boolean;
  declined: boolean;
  triedThisVisit: boolean;
  permission: string;
}): boolean =>
  state.hasReminder && !state.on && !state.declined && !state.triedThisVisit && state.permission === 'granted';

/** The offer of the notifications: only once there is a reminder (not on the first launch), and not put off for this visit. */
export const notificationsOffered = (state: { hasReminder: boolean; permission: string; laterThisVisit: boolean }): boolean =>
  state.hasReminder && notificationOfferDue(state.permission, state.laterThisVisit);

/** The dialog for the folder of the daily backup: the browser wants a click, and it was not put off for this visit. */
export const folderDialogDue = (state: { needsPermission: boolean; putOff: boolean }): boolean =>
  state.needsPermission && !state.putOff;

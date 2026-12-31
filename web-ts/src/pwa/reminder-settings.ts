// The switches of the reminders, as the Kotlin web app keeps them (WebSettings.kt): whether they are paused, and whether
// the reminder rings with its gong. Read by the reminders on the page and by the settings screen.
import { getBoolean, setBoolean } from '../data/settings';

export const PAUSED_KEY = 'windows_reminders_paused';
export const GONG_KEY = 'windows_reminder_gong';

/** Whether the reminders are paused: none is posted, and the due ones only stay on Today. */
export const remindersPaused = (): boolean => getBoolean(PAUSED_KEY) === true;

export const setRemindersPaused = (paused: boolean): void => setBoolean(PAUSED_KEY, paused);

/** Whether a reminder rings with the gong. On unless turned off. */
export const gongOn = (): boolean => getBoolean(GONG_KEY) !== false;

export const setGongOn = (on: boolean): void => setBoolean(GONG_KEY, on);

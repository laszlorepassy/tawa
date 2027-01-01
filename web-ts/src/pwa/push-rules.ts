// Reminders while the app is closed (Web Push): the plan the service worker reads, and whether the relay has to hear of
// the times again. The names of the practices stay in the browser; the relay gets only the times. A port of the rules in
// WebPush.kt, pure so that they are tested without a browser.

/** The localStorage key of this browser's subscription id, the same as the released app's. */
export const PUSH_ID_KEY = 'tawa.push';
/** The localStorage key of the times last given to the relay. */
export const PUSH_SENT_KEY = 'tawa.push.sent';
/** The cache where the plan is left for the service worker. */
export const PUSH_CACHE = 'push-tawa';
/** How many days of reminders the relay is given: after so long without opening the app, they stop. */
export const PUSH_DAYS = 3;

const DAY_MS = 24 * 60 * 60 * 1000;

export interface PlanReminder {
  /** Epoch milliseconds. */
  at: number;
  name: string;
}

/** What the service worker shows: the body, and the reminders with their practice names. */
export interface Plan {
  body: string;
  reminders: PlanReminder[];
}

export interface SentTimes {
  endpoint: string;
  times: number[];
}

/**
 * Whether the relay already has these [wanted] times for this subscription, so that nothing is sent. Times that have
 * passed are no change; a time added, or taken away while still to come, is one; so is a list that reaches half a day
 * short of its last time.
 */
export const alreadySent = (before: SentTimes | null, endpoint: string, wanted: readonly number[], now: number): boolean => {
  if (!before || before.endpoint !== endpoint) return false;
  const open = before.times.filter((time) => time > now);
  const last = before.times.length > 0 ? (before.times[before.times.length - 1] ?? 0) : 0;
  const same =
    open.every((time) => wanted.includes(time)) &&
    wanted.every((time) => open.includes(time) || (last > 0 && time > last));
  const lastWanted = wanted.length > 0 ? (wanted[wanted.length - 1] ?? 0) : 0;
  return same && (wanted.length === 0 || lastWanted - last < DAY_MS / 2);
};

/** The subscription id: [bytes] random bytes as hex, which is what the relay's address is made of. */
export const randomHex = (bytes: Uint8Array): string =>
  Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');

/** The address of the relay's push part, from its WebSocket address (wss://host becomes https://host). */
export const pushAddressOf = (relayUrl: string): string => relayUrl.replace('ws', 'http');

/** The times the relay is given, as numbers, in order. Empty when nothing is to come. */
export const timesOf = (reminders: readonly PlanReminder[]): number[] =>
  reminders.map((r) => r.at).sort((a, b) => a - b);

/** The plan as the service worker reads it; the text is also what is compared, to skip an unchanged one. */
export const planText = (plan: Plan): string => JSON.stringify(plan);

/** The body in the plan: a generic sentence, so that the worker needs no texts of its own. */
export const planFor = (body: string, reminders: readonly PlanReminder[]): Plan => ({
  body,
  reminders: reminders.slice().sort((a, b) => a.at - b.at),
});

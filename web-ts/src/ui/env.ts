// What the database layer needs from the page: the alarms and the clock. The alarms are the page's timers, which show the
// reminders while the page is open (src/pwa/alarms.ts); the reminders when it is closed are Web Push (src/pwa/push.svelte.ts).
import type { Env } from '../data/planner';
import { alarms } from '../pwa/alarms';

export const env: Env = {
  alarms,
  now: () => Date.now(),
};

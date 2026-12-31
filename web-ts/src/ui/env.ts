// What the database layer needs from the page: the alarms and the clock. Alarms are not on the web yet, so reminders
// are planned but nothing rings; a later task replaces this file with the real alarms.
import type { Env } from '../data/planner';

export const env: Env = {
  alarms: {
    schedule: async () => false,
    cancel: async () => {},
  },
  now: () => Date.now(),
};

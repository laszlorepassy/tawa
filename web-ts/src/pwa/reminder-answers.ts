// What the answers of a reminder write to the database: the real ReminderAnswering of reminder-question.ts. A "Yes" of a
// timed practice begins its sitting, whose end answers the reminder time (see sitting-record.ts); the others are
// answered here as a notification's answers are (entries.ts answerOccurrence).
import { answerOccurrence } from '../data/entries';
import { change } from '../ui/change';
import { env } from '../ui/env';
import { sittingView, startPracticeSitting } from '../ui/sitting/sitting.svelte';
import type { ReminderAnswering } from './reminder-question';

export const reminderAnswers: ReminderAnswering = {
  complete: (occurrenceId) => change((db) => answerOccurrence(db, env, occurrenceId, 'COMPLETED')),
  startSitting: async (notice) => {
    // Nothing is awaited before the sitting is asked for, so that the tap is still the one that starts it.
    if (sittingView.sitting !== null) return false;
    const slot = notice.slotId === null ? null : { practiceId: notice.practiceId, slotId: notice.slotId };
    await startPracticeSitting(notice.practiceId, slot);
    return sittingView.sitting !== null;
  },
  recordMalas: (occurrenceId, malas) =>
    change((db) => answerOccurrence(db, env, occurrenceId, 'COMPLETED', malas)),
  decline: (occurrenceId) => change((db) => answerOccurrence(db, env, occurrenceId, 'MISSED')),
};

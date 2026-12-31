// The question of one reminder, and what its three answers do: a port of ReminderQuestion.kt, the same on every platform.
// "Yes" (Begin for a timed practice) asks for the malas of a counted one, begins the sitting of a timed one (which answers
// the reminder at its end), or completes an untimed one. "No" declines it; "Later" leaves it open on Today. The answers
// are passed in, so that a test can run them; the page's dialog is ui/pwa/ReminderQuestion.svelte.
import type { PracticeType } from '../domain/model';

/** What the reminder is about: the occurrence, its practice, and the time it is for (`null` for a practice without one). */
export interface Notice {
  occurrenceId: number;
  practiceId: number;
  practiceName: string;
  practiceType: PracticeType;
  slotId: number | null;
}

/** What the answers of a reminder write. [ReminderAnswers] in reminder-answers.ts does it for real. */
export interface ReminderAnswering {
  complete(occurrenceId: number): Promise<void>;
  /** Starts the sitting of the time. `false` if it could not be started. */
  startSitting(notice: Notice): Promise<boolean>;
  recordMalas(occurrenceId: number, malas: number): Promise<void>;
  decline(occurrenceId: number): Promise<void>;
}

/** What a "Yes" leads to: the malas are asked for, the timer is started, the reminder is done, or nothing began. */
export type AfterYes = 'ASK_MALAS' | 'SITTING_STARTED' | 'COMPLETED' | 'NOT_STARTED';

export class ReminderQuestion {
  /** [takeDown] takes the reminder off the screen at once; it stays open on Today. */
  constructor(
    private readonly answers: ReminderAnswering,
    private readonly takeDown: (occurrenceId: number) => void,
  ) {}

  /**
   * "Yes". A counted practice asks for its malas first, so the reminder stays until they are given. A timed one starts
   * its sitting at once, within the tap, so that the sound may play. Nothing is awaited before the sitting starts.
   */
  yes(notice: Notice): Promise<AfterYes> {
    if (notice.practiceType === 'COUNT') return Promise.resolve<AfterYes>('ASK_MALAS');
    // At once, so that a second tap cannot start it again.
    this.takeDown(notice.occurrenceId);
    if (notice.practiceType === 'UNTIMED') {
      return this.answers.complete(notice.occurrenceId).then((): AfterYes => 'COMPLETED');
    }
    return this.answers
      .startSitting(notice)
      .then((started): AfterYes => (started ? 'SITTING_STARTED' : 'NOT_STARTED'));
  }

  /** The malas of a counted practice, after a "Yes". */
  async malas(notice: Notice, malas: number): Promise<void> {
    this.takeDown(notice.occurrenceId);
    await this.answers.recordMalas(notice.occurrenceId, malas);
  }

  /** "No": releases the time. */
  async no(notice: Notice): Promise<void> {
    this.takeDown(notice.occurrenceId);
    await this.answers.decline(notice.occurrenceId);
  }

  /** "Later": the reminder stays open on Today. */
  later(notice: Notice): void {
    this.takeDown(notice.occurrenceId);
  }
}

/** The label of the "Yes": "Begin" for a timed practice, "Yes" for the others. */
export const yesLabelKey = (type: PracticeType): 'timer_begin' | 'notification_action_yes' =>
  type === 'TIMED' ? 'timer_begin' : 'notification_action_yes';

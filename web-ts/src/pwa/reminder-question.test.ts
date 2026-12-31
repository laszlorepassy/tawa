// The question of a fired reminder, as ReminderQuestion.kt has it: "Yes" (Begin for a timed practice) starts what it
// starts, "No" declines, "Later" leaves the reminder open, and a counted practice asks for its malas first.
import { describe, expect, it, vi } from 'vitest';
import { type Notice, type ReminderAnswering, ReminderQuestion, yesLabelKey } from './reminder-question';

const notice = (overrides: Partial<Notice> = {}): Notice => ({
  occurrenceId: 11,
  practiceId: 2,
  practiceName: 'Shiné',
  practiceType: 'TIMED',
  slotId: 4,
  ...overrides,
});

const answers = (startSitting = true) => ({
  complete: vi.fn(async (_id: number) => {}),
  startSitting: vi.fn(async (_notice: Notice) => startSitting),
  recordMalas: vi.fn(async (_id: number, _malas: number) => {}),
  decline: vi.fn(async (_id: number) => {}),
});

const setup = (startSitting = true) => {
  const given = answers(startSitting);
  const taken: number[] = [];
  const question = new ReminderQuestion(given as ReminderAnswering, (id) => taken.push(id));
  return { given, taken, question };
};

describe('Yes', () => {
  it('of a timed practice begins its sitting, and takes the reminder down', async () => {
    const { given, taken, question } = setup();
    expect(await question.yes(notice())).toBe('SITTING_STARTED');
    expect(given.startSitting).toHaveBeenCalledWith(notice());
    expect(taken).toEqual([11]);
  });

  it('starts the sitting at once, within the tap: nothing is awaited before it', () => {
    const { given, question } = setup();
    void question.yes(notice());
    expect(given.startSitting).toHaveBeenCalledTimes(1);
  });

  it('that could not be started says so, and the reminder is still taken down', async () => {
    const { taken, question } = setup(false);
    expect(await question.yes(notice())).toBe('NOT_STARTED');
    expect(taken).toEqual([11]);
  });

  it('of an untimed practice completes it', async () => {
    const { given, taken, question } = setup();
    expect(await question.yes(notice({ practiceType: 'UNTIMED' }))).toBe('COMPLETED');
    expect(given.complete).toHaveBeenCalledWith(11);
    expect(given.startSitting).not.toHaveBeenCalled();
    expect(taken).toEqual([11]);
  });

  it('of a counted practice asks for the malas first, and keeps the reminder until they are given', async () => {
    const { given, taken, question } = setup();
    expect(await question.yes(notice({ practiceType: 'COUNT' }))).toBe('ASK_MALAS');
    expect(taken).toEqual([]);
    await question.malas(notice({ practiceType: 'COUNT' }), 108);
    expect(given.recordMalas).toHaveBeenCalledWith(11, 108);
    expect(taken).toEqual([11]);
  });
});

describe('No and Later', () => {
  it('No takes the reminder down and declines it', async () => {
    const { given, taken, question } = setup();
    await question.no(notice());
    expect(given.decline).toHaveBeenCalledWith(11);
    expect(taken).toEqual([11]);
  });

  it('Later only takes it off the page: nothing is answered, so it stays open on Today', () => {
    const { given, taken, question } = setup();
    question.later(notice());
    expect(taken).toEqual([11]);
    expect(given.complete).not.toHaveBeenCalled();
    expect(given.decline).not.toHaveBeenCalled();
    expect(given.startSitting).not.toHaveBeenCalled();
  });
});

describe('the label of Yes', () => {
  it('is Begin for a timed practice and Yes for the others', () => {
    expect(yesLabelKey('TIMED')).toBe('timer_begin');
    expect(yesLabelKey('COUNT')).toBe('notification_action_yes');
    expect(yesLabelKey('UNTIMED')).toBe('notification_action_yes');
  });
});

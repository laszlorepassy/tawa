import { describe, expect, it } from 'vitest';
import {
  applyTemplate,
  blankForm,
  clampInt,
  dailyGoalOf,
  earlierMalasToSave,
  firstFreeTime,
  formOfPractice,
  hasRepeatedTime,
  minuteOfTimeValue,
  newPracticeOf,
  signatureOf,
  timeValueOf,
} from './editor-form';

const stored = {
  id: 7,
  name: 'Zazen',
  colorArgb: 0xff7d9cc4 | 0,
  notes: null,
  timerMinutes: 25,
  practiceType: 'TIMED' as const,
  dailyGoal: 2,
  weeklyGoal: null,
  mantraGoal: null,
};

describe('firstFreeTime', () => {
  it('starts at 8:00 and moves on to the next free whole hour', () => {
    expect(firstFreeTime(new Set())).toBe(480);
    expect(firstFreeTime(new Set([480]))).toBe(540);
  });

  it('falls back to the first free minute once every whole hour is taken', () => {
    const hours = Array.from({ length: 24 }, (_, i) => (480 + i * 60) % 1440);
    expect(firstFreeTime(new Set(hours))).toBe(1);
  });
});

describe('reminder times', () => {
  it('finds a repeated time', () => {
    expect(hasRepeatedTime([{ key: 1, id: 0, minuteOfDay: 60 }, { key: 2, id: 0, minuteOfDay: 60 }])).toBe(true);
    expect(hasRepeatedTime([{ key: 1, id: 0, minuteOfDay: 60 }, { key: 2, id: 0, minuteOfDay: 61 }])).toBe(false);
  });

  it('reads and writes the HH:mm of a time field', () => {
    expect(minuteOfTimeValue('07:30')).toBe(450);
    expect(minuteOfTimeValue('')).toBeNull();
    expect(minuteOfTimeValue('24:00')).toBeNull();
    expect(timeValueOf(450)).toBe('07:30');
  });
});

describe('goals and templates', () => {
  it('follows the reminder times while no goal is set by hand', () => {
    const form = { ...blankForm(), slots: [{ key: 1, id: 0, minuteOfDay: 480 }, { key: 2, id: 0, minuteOfDay: 600 }, { key: 3, id: 0, minuteOfDay: 720 }] };
    expect(dailyGoalOf(form)).toBe(3);
    expect(dailyGoalOf({ ...form, chosenGoal: 5 })).toBe(5);
  });

  it('fills the form with a template, and keeps a mantra goal the template does not set', () => {
    const tawa = applyTemplate(blankForm(), 'TAWA', 'en');
    expect(tawa.name).toBe('Gompa');
    expect(tawa.slots).toHaveLength(8);
    expect(tawa.slots.map((s) => s.minuteOfDay)).toEqual([...tawa.slots.map((s) => s.minuteOfDay)].sort((a, b) => a - b));
    expect(tawa.chosenGoal).toBe(8);

    const kept = applyTemplate({ ...blankForm(), mantraGoal: 5000 }, 'ANY', 'en');
    expect(kept.mantraGoal).toBe(5000);
    const reset = applyTemplate({ ...blankForm(), mantraGoal: 111_111 }, 'ANY', 'en');
    expect(reset.mantraGoal).toBeNull();
  });
});

describe('saving', () => {
  it('saves a weekly goal as one daily sitting and drops empty notes', () => {
    const form = { ...formOfPractice(stored, [], 0), weeklyGoal: 3, notes: '   ' };
    const input = newPracticeOf(form);
    expect(input.dailyGoal).toBe(1);
    expect(input.weeklyGoal).toBe(3);
    expect(input.notes).toBeNull();
  });

  it('sends the earlier malas only for a counted practice whose malas were changed', () => {
    const pristine = formOfPractice(stored, [], 4);
    expect(earlierMalasToSave({ ...pristine, practiceType: 'COUNT', earlierMalas: 9 }, pristine)).toBe(9);
    expect(earlierMalasToSave({ ...pristine, practiceType: 'COUNT' }, pristine)).toBeNull();
    expect(earlierMalasToSave({ ...pristine, earlierMalas: 9 }, pristine)).toBeNull();
  });

  it('keeps a form the same when it is opened twice, whatever the keys of its reminder times', () => {
    const slots = [{ id: 3, minuteOfDay: 420 }];
    expect(signatureOf(formOfPractice(stored, slots, 0))).toBe(signatureOf(formOfPractice(stored, slots, 0)));
  });
});

describe('clampInt', () => {
  it('bounds a number, and takes the lowest for an unreadable field', () => {
    expect(clampInt(500, 1, 108)).toBe(108);
    expect(clampInt(-3, 0, 99)).toBe(0);
    expect(clampInt(Number.NaN, 1, 108)).toBe(1);
  });
});

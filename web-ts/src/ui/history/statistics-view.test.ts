import { describe, expect, it } from 'vitest';
import type { PracticeOfDay } from '../../domain/stats';
import { chartStepOf, chosenOf, shownPractices, toggledChoice, withAdded } from './statistics-view';

const practice = (practiceId: number): PracticeOfDay => ({
  practiceId,
  name: `P${practiceId}`,
  colorArgb: 0xff000000,
  type: 'TIMED',
  sittings: [],
  malas: 0,
});

const practices = [practice(1), practice(2), practice(3)];

describe('the views of the statistics', () => {
  it('gives each view its chart step, and the calendar none', () => {
    expect(chartStepOf('days')).toBe('DAY');
    expect(chartStepOf('weeks')).toBe('WEEK');
    expect(chartStepOf('months')).toBe('MONTH');
    expect(chartStepOf('calendar')).toBeNull();
  });
});

describe('the practices chosen', () => {
  it('shows all of them while none is chosen', () => {
    expect(shownPractices(practices, [])).toEqual(practices);
  });

  it('shows only the chosen ones, and forgets one that is gone', () => {
    expect(shownPractices(practices, [3, 9]).map((p) => p.practiceId)).toEqual([3]);
    expect(chosenOf(practices, [9])).toEqual([]);
    expect(shownPractices(practices, [9])).toEqual(practices);
  });

  it('adds a practice to the chosen ones, and leaves a chosen one out again', () => {
    expect(toggledChoice(practices, [], 2)).toEqual([2]);
    expect(toggledChoice(practices, [2], 3)).toEqual([2, 3]);
    expect(toggledChoice(practices, [2, 3], 2)).toEqual([3]);
    expect(toggledChoice(practices, [2], 2)).toEqual([]);
  });

  it('chooses an added practice only while some are chosen', () => {
    expect(withAdded([], 4)).toEqual([]);
    expect(withAdded([1], 4)).toEqual([1, 4]);
    expect(withAdded([1, 4], 4)).toEqual([1, 4]);
  });
});

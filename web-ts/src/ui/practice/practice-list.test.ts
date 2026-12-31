import { describe, expect, it } from 'vitest';
import type { PracticeRow } from '../../data/rows';
import { sortPractices } from './practice-list';

const practice = (id: number, name: string): PracticeRow => ({ id, name }) as PracticeRow;

describe('sortPractices', () => {
  it('lists the arranged practices first, in their places, then the others by name', () => {
    const all = [practice(1, 'Zazen'), practice(2, 'Avalokiteshvara'), practice(3, 'Bodhicitta'), practice(4, 'Ananda')];
    const places = new Map([[3, 0], [1, 1]]);
    expect(sortPractices(all, places, 'en').map((p) => p.name)).toEqual(['Bodhicitta', 'Zazen', 'Ananda', 'Avalokiteshvara']);
  });
});

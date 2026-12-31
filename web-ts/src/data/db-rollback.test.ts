// A ROLLBACK that fails must not hide the error that made the transaction fail.
import { describe, expect, it, vi } from 'vitest';
import { dbOf, type Exec } from './db';

describe('a failing transaction', () => {
  it('gives the error of the work even when the ROLLBACK fails too', async () => {
    const errors = vi.spyOn(console, 'error').mockImplementation(() => {});
    const raw: Exec = async (sql) => {
      if (sql === 'ROLLBACK') throw new Error('connection lost');
      return [];
    };
    const db = dbOf(raw);
    await expect(
      db.transaction(async () => {
        throw new Error('the change broke');
      }),
    ).rejects.toThrow('the change broke');
    expect(errors).toHaveBeenCalled();
    errors.mockRestore();
  });

  it('the work error is also given when the ROLLBACK works', async () => {
    const raw: Exec = async () => [];
    await expect(
      dbOf(raw).transaction(async () => {
        throw new Error('plain');
      }),
    ).rejects.toThrow('plain');
  });
});

import { describe, expect, test, vi } from 'vitest';
import { clearIconNumber } from './icon-number';

describe('the number on the icon', () => {
  test('is taken away', () => {
    const clearAppBadge = vi.fn(() => Promise.resolve());
    clearIconNumber({ clearAppBadge });
    expect(clearAppBadge).toHaveBeenCalledTimes(1);
  });

  test('is no error where there is no badge, or the browser refuses', () => {
    expect(() => clearIconNumber({})).not.toThrow();
    expect(() => clearIconNumber(undefined)).not.toThrow();
    expect(() => clearIconNumber({ clearAppBadge: () => Promise.reject(new Error('refused')) })).not.toThrow();
  });
});

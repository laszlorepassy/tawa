import { describe, expect, it } from 'vitest';
import texts from '../../texts.json';
import { cameraProblemOf } from './qr-camera';
import { CAMERA_TEXT, FAILED_KINDS, JOIN_TEXT, LOG_TEXT, STATUS_TEXT } from './sync-texts';

const keys = (map: Record<string, string>): string[] => Object.values(map);

describe('the texts of the sync', () => {
  it('has every text in both languages', () => {
    for (const key of [...keys(LOG_TEXT), ...keys(STATUS_TEXT), ...keys(JOIN_TEXT), ...keys(CAMERA_TEXT)]) {
      expect(texts.en, key).toHaveProperty(key);
      expect(texts.hu, key).toHaveProperty(key);
    }
  });

  it('marks only log kinds that exist as failures', () => {
    for (const kind of FAILED_KINDS) expect(LOG_TEXT).toHaveProperty(kind);
    expect(FAILED_KINDS.has('IN_SYNC')).toBe(false);
  });
});

describe('the camera problems', () => {
  it('says a denied camera is denied, and a missing one is missing', () => {
    expect(cameraProblemOf('NotAllowedError')).toBe('denied');
    expect(cameraProblemOf('SecurityError')).toBe('denied');
    expect(cameraProblemOf('NotFoundError')).toBe('missing');
    expect(cameraProblemOf('OverconstrainedError')).toBe('missing');
  });

  it('says a camera that is busy or unknown failed', () => {
    expect(cameraProblemOf('NotReadableError')).toBe('failed');
    expect(cameraProblemOf('')).toBe('failed');
  });
});

// Port of SyncSampleTest.kt. The constants are those of the released apps; they must not be changed.
import { describe, expect, it } from 'vitest';
import { codeOf, parseCode, roomOf, type Bytes } from './cipher';
import { type StateMessage, fingerprint, openMessage, sealMessage, toState } from './message';
import { answerKey, dayKey, practiceKey } from './items';

const CODE = "tawa-sync:1:AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
const ROOM = "cae091f6adb04f9c7f5dd19cd952666111e8d38967788c1aff1b4d2cded60075"
const FINGERPRINT = "b1707b3568c29422120f8f9dd6d067404ae86fe8fef2af0de298e8ee00d37624"

/** [MESSAGE], as the apps released in December 2026 encrypted it. */
const SEALED =
    "9k9vZm6c94N/0r9XVnZ9441CDNT1LD1sf79E2Joz5bpLW1wvLPTXPyM7GdOOewEWu0nuZHDUFoHaWAIM/yOT4Clxk6B6FbkjA8RX2d/J7/YV" +
        "FJQRpNEkScWcIpuDnReP9Ewth2UFb31eFPbdcgon4eGVWuYIOoNgsUWlwck+hWcZ9+6F2Alv62qPJJzSPwdqtlLYrX40vythn2JNjcjVa8" +
        "Cmp7WhZoKxRPYL3QHDZKLwGqh/iEEUkdj6S0ocycuxfKp1o1yv6U90CBVlnYEOMEzfZIjDbARdfjVr6fg0jOfOfQ2Pq/5EqGqkGaONVXfS" +
        "u5twgA+D79h7u4sVSd9eJkLk5+RDCmyKrKsYNrfzWVOYVp0cQO9ssUKTqS5FvuROTF9y0bcoFGifrB/YY4CB8MUQz+eqCLbGpZ57M2Ocb6" +
        "XO7pT3NFFmtYCdfXRQIVX3y6wcLgLlsXbgthkxXLWm1G5VO0vfE4TYqSFA7fopWXDeNzY3sGvpuiGR/aRsOgHHmwBea8o="

const bytesOf = (base64: string): Bytes => Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));

const secretOf = (code: string): Bytes => {
  const secret = parseCode(code);
  if (!secret) throw new Error('not a code');
  return secret;
};

/** [MESSAGE], as the apps released in December 2026 encrypted it. */
const MESSAGE: StateMessage = {
  type: 'state',
  // That of the released apps, not the current one.
  version: 3,
  items: [
    {
      key: practiceKey('p1'),
      at: 1_780_000_000_000,
      content: {
        type: 'practice',
        name: 'Ülő meditáció',
        colorArgb: -16_711_936,
        notes: null,
        archived: false,
        archivedAt: null,
        createdAt: '2026-05-28T20:26:40Z',
        timerMinutes: 20,
        practiceType: 'TIMED',
        dailyGoal: 2,
        mantraOrder: null,
        mantraGoal: null,
        weeklyGoal: null,
      },
      aliasOf: null,
    },
    {
      key: answerKey('p1', '2026-05-29', 's1'),
      at: 1_780_050_000_000,
      content: {
        type: 'entry',
        date: '2026-05-29',
        status: 'COMPLETED',
        value: null,
        answeredAt: '2026-05-29T10:20:00Z',
        source: 'IN_APP',
        minutes: 20,
        minuteOfDay: null,
        note: 'Csendes „reggel”',
      },
      aliasOf: null,
    },
    { key: dayKey('p2', '2026-05-29', 'd1'), at: 2, content: { type: 'amount', amount: 3 }, aliasOf: null },
  ],
};

/** What the released apps made has to stay readable, and the devices have to meet in the same room. */
describe('sync sample (SyncSampleTest.kt)', () => {
  const secret = secretOf(CODE);

  it('the code and the room are those of the released apps', async () => {
    expect(codeOf(secret)).toBe(CODE);
    expect(await roomOf(secret)).toBe(ROOM);
  });

  it('a message of a released app can be read', async () => {
    expect(await openMessage(secret, bytesOf(SEALED))).toEqual(MESSAGE);
  });

  it('a new message can be read back', async () => {
    expect(await openMessage(secret, await sealMessage(secret, MESSAGE))).toEqual(MESSAGE);
  });

  it('the fingerprint is that of the released apps', async () => {
    expect(await fingerprint(toState(MESSAGE))).toBe(FINGERPRINT);
  });
});

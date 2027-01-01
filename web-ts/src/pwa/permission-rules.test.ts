import { describe, expect, it, vi } from 'vitest';
import { folderDialogDue, notificationsOffered, pushAutoDue, settleAttempt } from './permission-rules';

describe('an attempt to get a permission', () => {
  it('on success: the state is read again, the offer put off, and no message', async () => {
    const refresh = vi.fn();
    const putOff = vi.fn();
    const failed = vi.fn();
    const ok = await settleAttempt(async () => true, { refresh, putOff, failed });
    expect(ok).toBe(true);
    expect(refresh).toHaveBeenCalledOnce();
    expect(putOff).toHaveBeenCalledOnce();
    expect(failed).not.toHaveBeenCalled();
  });

  // The blocked permission and the failing subscribe used to leave the dialog on the screen.
  it('on a refusal: the state is read again, the dialog goes away for this visit, and the user is told', async () => {
    const refresh = vi.fn();
    const putOff = vi.fn();
    const failed = vi.fn();
    const ok = await settleAttempt(async () => false, { refresh, putOff, failed });
    expect(ok).toBe(false);
    expect(refresh).toHaveBeenCalledOnce();
    expect(putOff).toHaveBeenCalledOnce();
    expect(failed).toHaveBeenCalledOnce();
  });

  it('on an error: the same as a refusal', async () => {
    const refresh = vi.fn();
    const putOff = vi.fn();
    const failed = vi.fn();
    const ok = await settleAttempt(
      () => Promise.reject(new Error('no gesture')),
      { refresh, putOff, failed },
    );
    expect(ok).toBe(false);
    expect(refresh).toHaveBeenCalledOnce();
    expect(putOff).toHaveBeenCalledOnce();
    expect(failed).toHaveBeenCalledOnce();
  });

  it('calls the attempt at once, so that it sees the click', () => {
    const attempt = vi.fn(async () => true);
    void settleAttempt(attempt, { putOff: () => {}, failed: () => {} });
    expect(attempt).toHaveBeenCalledOnce();
  });

  it('works without a refresh', async () => {
    const putOff = vi.fn();
    await settleAttempt(async () => true, { putOff, failed: () => {} });
    expect(putOff).toHaveBeenCalledOnce();
  });
});

describe('turning on the reminders of the closed app without a question', () => {
  const state = { hasReminder: true, on: false, declined: false, triedThisVisit: false, permission: 'granted' };

  it('is due once the notifications are allowed', () => {
    expect(pushAutoDue(state)).toBe(true);
  });

  // The browser's own question stays: nothing is done before its yes.
  it.each(['default', 'denied', 'unsupported'])('is not due while the permission is %s', (permission) => {
    expect(pushAutoDue({ ...state, permission })).toBe(false);
  });

  it.each([{ hasReminder: false }, { on: true }, { declined: true }, { triedThisVisit: true }])('is not due with %o', (change) => {
    expect(pushAutoDue({ ...state, ...change })).toBe(false);
  });
});

describe('the offer of the notifications', () => {
  const offer = { hasReminder: true, permission: 'default', laterThisVisit: false };

  // On the first launch there is no practice, so no reminder, and the question must not be asked yet.
  it('is not offered before there is a reminder', () => {
    expect(notificationsOffered({ ...offer, hasReminder: false })).toBe(false);
  });

  it('is offered with a reminder while the browser was not asked', () => {
    expect(notificationsOffered(offer)).toBe(true);
  });

  it('is not offered once answered, or put off for this visit', () => {
    expect(notificationsOffered({ ...offer, permission: 'granted' })).toBe(false);
    expect(notificationsOffered({ ...offer, permission: 'denied' })).toBe(false);
    expect(notificationsOffered({ ...offer, laterThisVisit: true })).toBe(false);
  });
});

describe('the dialog for the folder of the daily backup', () => {
  it('is due while the browser wants a click, and not put off', () => {
    expect(folderDialogDue({ needsPermission: true, putOff: false })).toBe(true);
  });

  // "Not now" must hold when the page is shown again after a sitting: it is kept in the module state.
  it('is not due once put off for this visit', () => {
    expect(folderDialogDue({ needsPermission: true, putOff: true })).toBe(false);
  });

  it('is not due when the folder needs no permission', () => {
    expect(folderDialogDue({ needsPermission: false, putOff: false })).toBe(false);
  });
});

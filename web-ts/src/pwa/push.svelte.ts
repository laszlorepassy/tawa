// Reminders while the app is closed (Web Push), on once the notifications are allowed, unless turned off in the settings. The relay is told only the times of
// the reminders (and the subscription); the names stay in the browser, where the service worker reads them (public/sw.js).
// A port of WebPush.kt, with the same relay protocol: the key at /push/key, and POST /push/<id> with the endpoint and times.
import {
  PUSH_CACHE,
  PUSH_ID_KEY,
  PUSH_SENT_KEY,
  alreadySent,
  planText,
  pushAddressOf,
  randomHex,
  type Plan,
  type SentTimes,
} from './push-rules';
import { RELAY_URL } from '../sync/relay';
import { notifications, refreshNotifications } from './notify.svelte';
import { settleAttempt } from './permission-rules';
import { showMessage } from '../ui/snackbar.svelte';
import { t } from '../ui/i18n.svelte';

const ADDRESS = pushAddressOf(RELAY_URL);
/** Set when the user turned them off (or put off the offer there once was): they are then not turned on by themselves. */
const DECLINED_KEY = 'tawa.push-offer-dismissed';

/** Whether the turning on was tried in this visit: it is then not tried by itself again until the page is opened anew. */
export const pushAsk = $state({ thisVisit: false });

/** `key`: the relay's public key, `null` until it is known or where there is no push. `on`: this browser has a subscription. */
export const push = $state({
  key: null as string | null,
  on: localStorage.getItem(PUSH_ID_KEY) !== null,
  /** The user turned them off. */
  declined: localStorage.getItem(DECLINED_KEY) !== null,
});

const setDeclined = (declined: boolean): void => {
  if (declined) localStorage.setItem(DECLINED_KEY, '1');
  else localStorage.removeItem(DECLINED_KEY);
  push.declined = declined;
};

/** Whether the switch is offered at all: on, or the relay's key is known. */
export const pushOffered = (): boolean => push.on || push.key !== null;

/** The plan last handed over, so that an unchanged one is not sent again. */
let lastPlan: string | null = null;

/** The relay's key, if this browser can do push and the relay has one. Called when the settings are shown. */
export const findPushKey = async (): Promise<void> => {
  if (push.key !== null || !('PushManager' in window) || !('serviceWorker' in navigator)) return;
  try {
    const answer = await fetch(`${ADDRESS}/push/key`);
    const key = answer.ok ? await answer.text() : '';
    push.key = key || null;
  } catch {
    // Without a network the key is asked for again the next time the settings are shown.
  }
};

/**
 * Turns the reminders on from the switch of the settings: asks the browser for the notifications, and subscribes. It must be
 * called straight from the click, so the browser sees the user's gesture. Resolves `true` when it is on; a failure is told.
 */
export const turnPushOn = (): Promise<boolean> => {
  setDeclined(false);
  return settleAttempt(subscribeForPush, {
    refresh: refreshNotifications,
    putOff: () => (pushAsk.thisVisit = true),
    failed: () => showMessage(t('web_push_failed')),
  });
};

/**
 * Turns them on without a question of the app: once the notifications are allowed, or from the click that allows them. A
 * failure is silent (the settings switch remains), but a refusal of the browser's question is told.
 */
export const turnPushOnQuietly = (): Promise<boolean> =>
  settleAttempt(subscribeForPush, {
    refresh: refreshNotifications,
    putOff: () => (pushAsk.thisVisit = true),
    failed: () => {
      if (notifications.permission === 'denied') showMessage(t('web_permission_refused'));
    },
  });

/** The switch turned off by the user. */
export const declinePush = (): Promise<void> => {
  setDeclined(true);
  return turnPushOff();
};

const subscribeForPush = async (): Promise<boolean> => {
  const serverKey = push.key;
  if (serverKey === null) return false;
  try {
    if ((await Notification.requestPermission()) !== 'granted') return false;
    // The browser has answered: the cached permission is read again before the subscription, so that nothing asks twice.
    refreshNotifications();
    const registration = await navigator.serviceWorker.ready;
    const old = await registration.pushManager.getSubscription();
    if (old) await old.unsubscribe();
    await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: serverKey });
    localStorage.removeItem(PUSH_SENT_KEY);
    localStorage.setItem(PUSH_ID_KEY, randomHex(crypto.getRandomValues(new Uint8Array(32))));
    push.on = true;
    lastPlan = null;
    return true;
  } catch (failure) {
    console.log('Push: ' + failure);
    return false;
  }
};

/** Turns them off: the relay is told to forget the times, and the browser's subscription ends. */
export const turnPushOff = async (): Promise<void> => {
  const id = localStorage.getItem(PUSH_ID_KEY);
  localStorage.removeItem(PUSH_ID_KEY);
  localStorage.removeItem(PUSH_SENT_KEY);
  push.on = false;
  lastPlan = null;
  try {
    await caches.delete(PUSH_CACHE);
    const registration = await navigator.serviceWorker.getRegistration();
    const subscription = registration && (await registration.pushManager.getSubscription());
    if (!subscription) return;
    const body = JSON.stringify({ endpoint: subscription.endpoint, times: [] });
    await subscription.unsubscribe();
    if (id) await fetch(`${ADDRESS}/push/${id}`, { method: 'POST', body });
  } catch (failure) {
    console.log('Push: ' + failure);
  }
};

/**
 * Hands the plan of the reminders to the service worker and the times to the relay, when the page has them. Called again
 * and again while the page is open; only an unchanged plan is skipped, and a failed one is tried again at the next round.
 */
export const updatePush = (plan: Plan, times: readonly number[]): void => {
  if (!push.on) return;
  const text = planText(plan);
  if (text === lastPlan) return;
  lastPlan = text;
  void sendPlan(text, times).then((done) => {
    if (!done) lastPlan = null;
  });
};

const sentBefore = (): SentTimes | null => {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(PUSH_SENT_KEY) ?? 'null');
    return value && typeof value === 'object' ? (value as SentTimes) : null;
  } catch {
    return null;
  }
};

/**
 * A subscription the browser dropped is made again where it may be without asking. Where it may not, the reminders are
 * turned off, so that the switch does not promise what will not come.
 */
const renew = async (registration: ServiceWorkerRegistration): Promise<PushSubscription | null> => {
  if (Notification.permission === 'granted') {
    await findPushKey();
    // Without a network the key is not known yet: tried again at the next round.
    if (push.key === null) return null;
    return registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: push.key });
  }
  await turnPushOff();
  return null;
};

/** The plan is left where the worker finds it; the relay is asked only when it has to know the times. */
const sendPlan = async (text: string, times: readonly number[]): Promise<boolean> => {
  try {
    const id = localStorage.getItem(PUSH_ID_KEY);
    const registration = await navigator.serviceWorker.ready;
    if (!id) return false;
    const subscription = (await registration.pushManager.getSubscription()) ?? (await renew(registration));
    if (!subscription) return false;
    const cache = await caches.open(PUSH_CACHE);
    await cache.put('plan', new Response(text));
    const wanted = times.slice().sort((a, b) => a - b);
    if (alreadySent(sentBefore(), subscription.endpoint, wanted, Date.now())) return true;
    // Sent as plain text, so that the browser does not ask the relay for permission first.
    const body = JSON.stringify({ endpoint: subscription.endpoint, times: wanted });
    const answer = await fetch(`${ADDRESS}/push/${id}`, { method: 'POST', body });
    if (answer.ok) {
      localStorage.setItem(PUSH_SENT_KEY, JSON.stringify({ endpoint: subscription.endpoint, times: wanted }));
    }
    return answer.ok;
  } catch (failure) {
    console.log('Push: ' + failure);
    return false;
  }
};


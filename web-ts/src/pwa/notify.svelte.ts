// The browser's notifications: what it says (for the notice over the app and the settings row, so that an answer given in
// one is seen in the other), the question itself, and the notification of a reminder. A port of WebNotifications.kt.
import { notificationOfferDue, notificationStatusOf, shouldNotify, type NotificationStatus } from './notice-rules';

const permissionOf = (): string => ('Notification' in window ? Notification.permission : 'unsupported');

/** `granted`, `denied`, `default` (not asked yet), or `unsupported`. */
export const notifications = $state({ permission: permissionOf() });

/** The user may have changed it in the browser's own settings. */
export const refreshNotifications = (): void => {
  notifications.permission = permissionOf();
};

export const notificationStatus = (): NotificationStatus => notificationStatusOf(notifications.permission);

/**
 * Asks the browser, when it was not asked before. It must be called straight from a click: a browser that does not see the
 * user's gesture shows nothing, and the question stays open for the next time.
 */
export const askForNotifications = (): void => {
  refreshNotifications();
  if (notifications.permission !== 'default') return;
  void Notification.requestPermission().then((answer) => {
    notifications.permission = answer;
  });
};

/** The state of the notice over the app: the offer, unless it was put off for this visit. */
let laterThisVisit = $state(false);
export const offerNotifications = (): boolean => notificationOfferDue(notifications.permission, laterThisVisit);
export const putOffNotifications = (): void => {
  laterThisVisit = true;
};

/**
 * Shows a notification, when the page is not the one in use (on that page the app says it itself). On Android and an
 * installed iPhone page a notification can only come through the service worker, which is used when it is there.
 */
export const showNotification = (title: string, body: string, tag: string, onTap?: () => void): void => {
  if (!('Notification' in window) || Notification.permission !== 'granted') return;
  if (!shouldNotify({ visible: document.visibilityState === 'visible', focused: document.hasFocus() })) return;
  const options: NotificationOptions = { body, tag, icon: 'icons/icon-192.png' };
  const plain = (): void => {
    try {
      new Notification(title, options).onclick = () => {
        window.focus();
        onTap?.();
      };
    } catch {
      // The browser refuses it: nothing else to try.
    }
  };
  if (!navigator.serviceWorker) return plain();
  navigator.serviceWorker
    .getRegistration()
    .then((registration) => (registration && registration.active ? registration.showNotification(title, options) : plain()))
    .catch(plain);
};

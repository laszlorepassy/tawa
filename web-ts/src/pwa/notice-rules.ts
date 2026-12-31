// The rules of the notes over the app and of the settings rows for the web app: the install guide (for an iPhone that
// does not have the page on its Home Screen), the notifications, and how often the browser is asked for a new version.
// Pure; the browser's answers are read in install.svelte.ts, notify.ts and service-worker.ts.

/** The localStorage key of the install guide: set once the user has chosen *Not now* (or *Got it*). Same as the released app. */
export const INSTALL_DISMISSED_KEY = 'tawa.install-guide-dismissed';

/** How often the browser is asked for a new version while the page stays open: the released app's two hours. */
export const LOOK_PERIOD_MS = 2 * 60 * 60 * 1000;

/** Whether the browser is on an iPhone or iPod, from the user agent (any browser there). */
export const isIphoneAgent = (userAgent: string): boolean => /iPhone|iPod/.test(userAgent);

/** The iPhone guide: due on an iPhone while the page is not installed, until it is dismissed. */
export const installGuideDue = (flags: { iphone: boolean; installed: boolean; dismissed: boolean }): boolean =>
  flags.iphone && !flags.installed && !flags.dismissed;

/** What the install row of the settings offers: nothing while it is installed, the browser's own prompt where there is one. */
export type InstallOption = 'INSTALLED' | 'PROMPT' | 'GUIDE' | 'NONE';

export const installOptionOf = (flags: { installed: boolean; canPrompt: boolean; iphone: boolean }): InstallOption => {
  if (flags.installed) return 'INSTALLED';
  if (flags.canPrompt) return 'PROMPT';
  return flags.iphone ? 'GUIDE' : 'NONE';
};

/** The notifications as the settings say them. `unsupported` is a browser without them. */
export type NotificationStatus = 'ON' | 'OFF' | 'DENIED' | 'UNSUPPORTED';

export const notificationStatusOf = (permission: string): NotificationStatus => {
  switch (permission) {
    case 'granted':
      return 'ON';
    case 'denied':
      return 'DENIED';
    case 'default':
      return 'OFF';
    default:
      return 'UNSUPPORTED';
  }
};

/** The offer of the notifications: while the browser was not asked, and not put off for this visit. */
export const notificationOfferDue = (permission: string, laterThisVisit: boolean): boolean =>
  permission === 'default' && !laterThisVisit;

/** A notification is shown only when the page is not the one in use; on that page the app itself says it. */
export const shouldNotify = (page: { visible: boolean; focused: boolean }): boolean => !(page.visible && page.focused);

/** Whether the browser is to be asked for a new version now: when the last ask is at least the period ago. */
export const isLookDue = (lastLook: number, now: number, period: number = LOOK_PERIOD_MS): boolean => now - lastLook >= period;

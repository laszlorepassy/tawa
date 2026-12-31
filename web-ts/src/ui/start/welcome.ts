// When the welcome screen (route 'start') is shown: once after the first opening in the browser, and once more the
// first time the app runs installed (display-mode standalone), even if it was seen in the browser before.
import { getBoolean, setBoolean } from '../../data/settings';

/** The Kotlin app's flag of the first start (ReminderSettingsStore), so that the two keep the same meaning. */
export const ONBOARDING_DONE_KEY = 'onboarding_done';
/** Set once the welcome has been shown in the installed app. */
export const INSTALLED_SHOWN_KEY = 'start_installed_shown';

/** Whether the page runs as an installed app: the standalone display mode, or iOS's own flag for it. */
export const isInstalledApp = (): boolean =>
  (typeof window !== 'undefined' && window.matchMedia?.('(display-mode: standalone)').matches === true) ||
  (typeof navigator !== 'undefined' && (navigator as Navigator & { standalone?: boolean }).standalone === true);

/** The rule itself, without the storage: due while never shown here, or installed and never shown installed. */
export const welcomeDue = (flags: { onboardingDone: boolean; installedShown: boolean }, installed: boolean): boolean =>
  !flags.onboardingDone || (installed && !flags.installedShown);

/** Whether the welcome is due now. */
export const isWelcomeDue = (): boolean =>
  welcomeDue(
    { onboardingDone: getBoolean(ONBOARDING_DONE_KEY) === true, installedShown: getBoolean(INSTALLED_SHOWN_KEY) === true },
    isInstalledApp(),
  );

/** Records that the welcome is being shown: in the browser, and in the installed app when it runs so. */
export const markWelcomeShown = (installed: boolean): void => {
  setBoolean(ONBOARDING_DONE_KEY, true);
  if (installed) setBoolean(INSTALLED_SHOWN_KEY, true);
};

// The install offer. Where the browser offers its own install (Chromium, Android), the offer uses it; on an iPhone the
// guide says how to add the page to the Home Screen, since Safari has no such prompt. "Not now" hides the offer; the
// settings keep it. The released app had the iPhone guide only, with the same stored flag.
import {
  INSTALL_ASK_KEY,
  INSTALL_DISMISSED_KEY,
  installAskOf,
  installGuideDue,
  installOptionOf,
  isIphoneAgent,
  type InstallAsk,
  type InstallOption,
} from './notice-rules';

/** The query parameter of the web site's install button: `./?install`. */
export const INSTALL_PARAM = 'install';
/** Chrome offers its prompt only after a tap and half a minute on the page. */
const PROMPT_WAIT_MS = 45_000;

/** The event of Chromium's install prompt (not in every TypeScript library). */
interface InstallPromptEvent extends Event {
  prompt(): Promise<void>;
}

/** Whether the page runs as an installed app: the standalone display mode, or iOS's own flag for it. */
export const isInstalled = (): boolean =>
  window.matchMedia('(display-mode: standalone)').matches || (navigator as Navigator & { standalone?: boolean }).standalone === true;

export const install = $state({
  installed: false,
  iphone: false,
  /** Safari on a Mac: no prompt, but File, then Add to Dock. */
  macSafari: false,
  canPrompt: false,
  dismissed: localStorage.getItem(INSTALL_DISMISSED_KEY) !== null,
  /** The page was opened for installing. */
  asked: false,
  justInstalled: false,
  prompted: false,
  waitedOut: false,
});

const startInstallAsk = (): void => {
  const url = new URL(window.location.href);
  if (url.searchParams.has(INSTALL_PARAM)) {
    sessionStorage.setItem(INSTALL_ASK_KEY, '1');
    url.searchParams.delete(INSTALL_PARAM);
    history.replaceState(history.state, '', url.href);
  }
  install.asked = sessionStorage.getItem(INSTALL_ASK_KEY) !== null;
  if (install.asked) setTimeout(() => (install.waitedOut = true), PROMPT_WAIT_MS);
};

let deferred: InstallPromptEvent | null = null;

/**
 * Listens for the browser's install prompt, and for the installation. Called once, before the page is drawn, because the
 * browser offers the prompt early.
 */
export const startInstallWatch = (): void => {
  startInstallAsk();
  install.installed = isInstalled();
  install.iphone = isIphoneAgent(navigator.userAgent);
  const agent = navigator.userAgent;
  install.macSafari =
    /Macintosh/.test(agent) && /Safari/.test(agent) && !/Chrome|Chromium|Edg|OPR|Firefox|FxiOS|CriOS/.test(agent) && navigator.maxTouchPoints <= 1;
  window.addEventListener('beforeinstallprompt', (event) => {
    // Kept, so that the offer's button can show the browser's own prompt from the click.
    event.preventDefault();
    deferred = event as InstallPromptEvent;
    install.canPrompt = true;
  });
  window.addEventListener('appinstalled', () => {
    deferred = null;
    install.canPrompt = false;
    install.installed = true;
    install.justInstalled = true;
  });
};

/** What the settings row offers now. */
export const installOption = (): InstallOption => installOptionOf(install);

/** The notice over the app: the browser's own offer, or the iPhone guide, while it is not dismissed. */
export const installNotice = (): 'PROMPT' | 'GUIDE' | 'MAC' | 'NONE' => {
  if (install.dismissed || install.installed) return 'NONE';
  if (install.canPrompt) return 'PROMPT';
  if (install.macSafari) return 'MAC';
  return installGuideDue({ iphone: install.iphone, installed: install.installed, dismissed: install.dismissed }) ? 'GUIDE' : 'NONE';
};

/** What the page opened for installing shows now. */
export const installAsk = (): InstallAsk =>
  installAskOf({ ...install, standalone: isInstalled(), promptable: 'onbeforeinstallprompt' in window });

/** The request to install is over. */
export const closeInstallAsk = (): void => {
  sessionStorage.removeItem(INSTALL_ASK_KEY);
  install.asked = false;
};

/** Shows the browser's install prompt. Called straight from the click. */
export const promptInstall = (): void => {
  const event = deferred;
  if (!event) return;
  deferred = null;
  install.canPrompt = false;
  install.prompted = true;
  void event.prompt();
  // Asked and answered: if it is accepted, `appinstalled` still says so.
  if (install.asked) sessionStorage.removeItem(INSTALL_ASK_KEY);
};

/** "Not now": the offer is hidden; the settings still have it. */
export const dismissInstallOffer = (): void => {
  localStorage.setItem(INSTALL_DISMISSED_KEY, '1');
  install.dismissed = true;
};

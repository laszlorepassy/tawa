// What the app is doing now, as the quiet update asks it.
import { dbStatus } from '../data/app-db.svelte';
import { mayUpdateQuietly } from '../pwa/update-rules';
import { hasSubView, nav } from './nav.svelte';
import { sittingView } from './sitting/sitting.svelte';

export const mayUpdateNow = (): boolean =>
  mayUpdateQuietly({
    hidden: document.visibilityState === 'hidden',
    ready: dbStatus() === 'ready',
    route: nav.route,
    subView: hasSubView(),
    sitting: sittingView.active,
    // A permission's question holds nothing that a reload would lose.
    dialog: document.querySelector('dialog[open]:not(.permission)') !== null,
  });

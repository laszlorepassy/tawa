import type { IconName } from './iconName';
import type { MainScreen } from './routes';

/** The glyph of each main screen, as in MainScreen.kt. */
export const SCREEN_ICONS: Record<MainScreen, IconName> = {
  practices: 'Beads',
  reminders: 'Clock',
  statistics: 'Bars',
  backup: 'Export',
  sync: 'Sync',
  settings: 'Gear',
  about: 'Info',
};

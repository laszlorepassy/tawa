import type { TextKey } from './i18n.svelte';

/** The main screens, in the order of the navigation. Those from `backup` on are opened from the page "More". */
export const MAIN_SCREENS = ['practices', 'reminders', 'statistics', 'backup', 'sync', 'settings', 'about'] as const;
export type MainScreen = (typeof MAIN_SCREENS)[number];

export const SCREEN_LABELS: Record<MainScreen, TextKey> = {
  practices: 'menu_practices',
  reminders: 'menu_reminders',
  statistics: 'menu_statistics',
  backup: 'export_title',
  sync: 'sync_title',
  settings: 'menu_settings',
  about: 'menu_about',
};

export const isUnderMore = (screen: MainScreen): boolean => MAIN_SCREENS.indexOf(screen) >= 3;

export type Route =
  | { name: 'main'; screen: MainScreen }
  | { name: 'more' }
  | { name: 'start' }
  | { name: 'joinSync' }
  | { name: 'practice'; practiceId: number; from: Route }
  | { name: 'freeTimer' }
  | { name: 'editor'; practiceId: number | null; from: Route; addsReminder: boolean };

export const HOME: Route = { name: 'main', screen: 'practices' };
export const TODAY: Route = { name: 'main', screen: 'reminders' };

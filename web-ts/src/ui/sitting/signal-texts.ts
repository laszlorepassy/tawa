// The names of what can be chosen of a sitting's signals, for the settings and the icons under the timer.
import { t, type TextKey } from '../i18n.svelte';
import { EVERY_MINUTES } from './sitting-types';
import type { GongSound, IntervalGong } from './sitting-types';

export const SOUND_LABEL: Record<GongSound, TextKey> = {
  SMALL_BOWL: 'gong_sound_small_bowl',
  LARGE_BOWL: 'gong_sound_large_bowl',
  GONG: 'gong_sound_gong',
  TEMPLE_BELL: 'gong_sound_temple_bell',
  TINGSHA: 'gong_sound_tingsha',
};

export const intervalLabel = (interval: IntervalGong): string => {
  if (interval === 'OFF') return t('settings_off');
  if (interval === 'HALFWAY') return t('settings_sitting_interval_halfway');
  return t('settings_sitting_interval_every', EVERY_MINUTES[interval] ?? 0);
};

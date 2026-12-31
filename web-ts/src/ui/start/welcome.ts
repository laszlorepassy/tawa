// Whether the start screen (route 'start') is shown when the app starts: at every start, until the owner turns it off.
import { getBoolean, setBoolean } from '../../data/settings';

export const SHOW_START_KEY = 'start_every_launch';

export const showStartOn = (): boolean => getBoolean(SHOW_START_KEY) !== false;

export const setShowStart = (on: boolean): void => setBoolean(SHOW_START_KEY, on);

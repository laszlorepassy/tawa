// The sitting as the browser keeps it, in the formats of the released web app (BrowserSitting.kt, SittingSetup.kt,
// SittingSignal.kt, GongSound.kt, SittingMarks.kt). The names of the enums are stored, so they stay as they are.
import type { LocalDate } from '../../domain/model';

export type GongSound = 'SMALL_BOWL' | 'LARGE_BOWL' | 'GONG' | 'TEMPLE_BELL' | 'TINGSHA';
export type IntervalGong =
  | 'OFF'
  | 'HALFWAY'
  | 'EVERY_5'
  | 'EVERY_10'
  | 'EVERY_15'
  | 'EVERY_20'
  | 'EVERY_30'
  | 'EVERY_60';
export type SittingText = 'OPENING' | 'DEDICATION';
export type SittingMoment = 'START' | 'END';
/** What is heard at the start or the end of a sitting: a sound, or nothing. */
export type SoundChoice = GongSound | 'NONE';

export const SOUNDS: readonly GongSound[] = ['SMALL_BOWL', 'LARGE_BOWL', 'GONG', 'TEMPLE_BELL', 'TINGSHA'];
export const INTERVALS: readonly IntervalGong[] = [
  'OFF',
  'HALFWAY',
  'EVERY_5',
  'EVERY_10',
  'EVERY_15',
  'EVERY_20',
  'EVERY_30',
  'EVERY_60',
];

/** The recording of each sound, as the build copies it (without the extension). */
export const SOUND_FILE: Record<GongSound, string> = {
  SMALL_BOWL: 'chime',
  LARGE_BOWL: 'large_bowl',
  GONG: 'gong',
  TEMPLE_BELL: 'temple_bell',
  TINGSHA: 'tingsha',
};

/** The minutes between two gongs of an interval; `null` for the ones that are not periodic. */
export const EVERY_MINUTES: Partial<Record<IntervalGong, number>> = {
  EVERY_5: 5,
  EVERY_10: 10,
  EVERY_15: 15,
  EVERY_20: 20,
  EVERY_30: 30,
  EVERY_60: 60,
};

/** How a sitting is signalled, and which texts go with it. */
export interface SittingSetup {
  isHeardOnPc: boolean;
  startSound: SoundChoice;
  endSound: SoundChoice;
  intervalGong: IntervalGong;
  /** The sound of the gongs in between. */
  intervalSound: GongSound;
  opening: boolean;
  dedication: boolean;
}

/** What was chosen of a setup; `undefined` is left to the general one (SetupChoices in SittingSetup.kt). */
export interface SetupChoices {
  minutes?: number | null;
  practiceMinutes?: number | null;
  isHeardOnPc?: boolean | null;
  startSound?: SoundChoice | null;
  endSound?: SoundChoice | null;
  intervalGong?: IntervalGong | null;
  intervalSound?: GongSound | null;
  opening?: boolean | null;
  dedication?: boolean | null;
}

/** The reminder time a sitting began from; `slotId` is `null` for a practice without any. */
export interface SittingSlot {
  practiceId: number;
  slotId: number | null;
}

/** A running (or paused) sitting. Times are epoch milliseconds, the wall clock. */
export interface Sitting {
  /** When it ends, while it is not paused. */
  endAt: number;
  /** When it began; a sign from before it belongs to an earlier sitting. */
  startAt: number;
  /** Always 0 on the web: the wall clock does not restart with the device. */
  boot: number;
  minutes: number;
  date: LocalDate;
  startMinute: number;
  name: string | null;
  slot: SittingSlot | null;
  /** Stopped before its end; `minutes` is then what was sat. */
  interrupted: boolean;
  /** Its whole length, kept when its end passed while the page was gone: the owner is asked whether it was sat through. */
  fullMinutes?: number;
  /** The gongs in between, on the clock of `startAt`. */
  marks: number[];
  practiceId: number | null;
  setup: SittingSetup;
  /** On the free timer: it belongs to no practice and is recorded nowhere. */
  isFree: boolean;
  /** When it was paused, and the time left then; both `null` while it runs. */
  pausedAt: number | null;
  pausedLeft: number | null;
}

/** What is to be sat: the length, the practice (if any) and its setup. */
export interface SittingPlan {
  minutes: number;
  name: string | null;
  practiceId: number | null;
  slot: SittingSlot | null;
  setup: SittingSetup;
  isFree: boolean;
}

/** What a sitting was recorded as, shown on the screen after its end (SittingOutcome in SittingRecorder.kt). */
export interface SittingOutcome {
  practiceId: number;
  name: string;
  date: LocalDate;
  /** Negative for a sitting beyond the reminder times; `0` (NO_SLOT) for a practice without any. */
  slotId: number;
  minutes: number;
  interrupted: boolean;
  note: string | null;
  /** The length to ask about ("did you sit it through?"); `null` or absent when there is nothing to ask. */
  fullMinutes?: number | null;
  /** When the sitting ran out: the time since which overtime can be added. */
  overtimeSince: number | null;
  setup: SittingSetup;
  isFree: boolean;
}

export const DEFAULT_SETUP: SittingSetup = {
  isHeardOnPc: true,
  startSound: 'SMALL_BOWL',
  endSound: 'SMALL_BOWL',
  intervalGong: 'OFF',
  intervalSound: 'SMALL_BOWL',
  opening: false,
  dedication: false,
};

/** The setup of [general] with what [choices] changes. */
export const overSetup = (general: SittingSetup, choices: SetupChoices | undefined): SittingSetup => ({
  isHeardOnPc: choices?.isHeardOnPc ?? general.isHeardOnPc,
  startSound: choices?.startSound ?? general.startSound,
  endSound: choices?.endSound ?? general.endSound,
  intervalGong: choices?.intervalGong ?? general.intervalGong,
  // Before it could be chosen, the gongs in between had the start's sound; they keep it until one is chosen.
  intervalSound:
    choices?.intervalSound ?? (choices?.startSound && choices.startSound !== 'NONE' ? choices.startSound : general.intervalSound),
  opening: choices?.opening ?? general.opening,
  dedication: choices?.dedication ?? general.dedication,
});

/** The sound of a moment of [setup]; `INTERVAL` is a gong in between. */
export const soundOf = (setup: SittingSetup, moment: SittingMoment | 'INTERVAL'): SoundChoice =>
  moment === 'START' ? setup.startSound : moment === 'END' ? setup.endSound : setup.intervalSound;

/** The cue of a moment: the sound and whether the PC hears it (SittingCue in SittingSignal.kt). */
export interface SittingCue {
  sound: SoundChoice;
  isHeardOnPc: boolean;
}

export const cueOf = (setup: SittingSetup, moment: SittingMoment | 'INTERVAL'): SittingCue => ({
  sound: soundOf(setup, moment),
  isHeardOnPc: setup.isHeardOnPc,
});

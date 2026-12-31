// The gongs and the signals of a sitting in the browser (BrowserGong.kt, WebSignals.kt). The browser lets a sound play
// only after a tap or a key press, so the first one enables the audio; until then, and where the browser has no Web
// Audio, the sound stays silent and nothing fails. The recordings are the same files as the other apps'.
import { SOUND_FILE, signalChimes, signalVibrates, type GongSound, type SittingCue } from './sitting-types';

let context: AudioContext | null = null;
const buffers = new Map<string, Promise<AudioBuffer>>();
let current: AudioBufferSourceNode | null = null;
/** Counts the sounds asked for: one that comes late, after a stop or a newer sound, is dropped. */
let turn = 0;
let listening = false;

/** A sound asked for later than this, after a suspended audio was resumed, would be late: it is dropped. */
const LATE_MILLIS = 3000;

const audio = (): AudioContext | null => {
  if (context) return context;
  if (typeof window === 'undefined') return null;
  const AudioContextClass =
    window.AudioContext ?? (window as Window & { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
  if (!AudioContextClass) return null;
  try {
    context = new AudioContextClass();
  } catch {
    return null;
  }
  return context;
};

/** Enables the audio. Called from a tap: the Begin button calls it directly, and any tap or key press after it. */
export const unlockAudio = (): void => {
  const ctx = audio();
  if (ctx && ctx.state !== 'running') ctx.resume().catch(() => {});
};

const listenForTaps = (): void => {
  if (listening || typeof document === 'undefined') return;
  listening = true;
  for (const type of ['pointerdown', 'keydown'] as const) {
    document.addEventListener(type, unlockAudio, { capture: true, passive: true });
  }
};

const load = (ctx: AudioContext, sound: GongSound): Promise<AudioBuffer> => {
  const file = `${import.meta.env.BASE_URL}sounds/${SOUND_FILE[sound]}.wav`;
  const known = buffers.get(file);
  if (known) return known;
  const loaded = fetch(file)
    .then((response) => response.arrayBuffer())
    .then((bytes) => ctx.decodeAudioData(bytes));
  loaded.catch(() => buffers.delete(file));
  buffers.set(file, loaded);
  return loaded;
};

/** Stops the sound that plays, and any that is still on its way. */
export const stopSound = (): void => {
  turn++;
  if (current) {
    try {
      current.stop();
    } catch {
      // Already stopped.
    }
    current = null;
  }
};

/** Plays [sound] once; a newer sound or a stop takes its place. Silent where the audio is not available. */
export const playSound = (sound: GongSound): void => {
  stopSound();
  listenForTaps();
  const ctx = audio();
  if (!ctx) return;
  const mine = turn;
  const asked = Date.now();
  const start = (buffer: AudioBuffer) => {
    const source = ctx.createBufferSource();
    source.buffer = buffer;
    source.connect(ctx.destination);
    source.onended = () => {
      if (current === source) current = null;
    };
    current = source;
    source.start();
  };
  unlockAudio();
  load(ctx, sound)
    .then((buffer) => {
      if (mine !== turn) return;
      if (ctx.state === 'running') {
        start(buffer);
        return;
      }
      ctx.resume().then(() => {
        if (mine === turn && Date.now() - asked < LATE_MILLIS) start(buffer);
      }, () => {});
    })
    .catch(() => {});
};

/** Vibrates where the device can; the browser of a PC cannot, and the signal is then only heard. */
export const vibrate = (): void => {
  if (typeof navigator === 'undefined' || typeof navigator.vibrate !== 'function') return;
  try {
    navigator.vibrate([300, 150, 300]);
  } catch {
    // Not allowed here: the signal is then only heard.
  }
};

/** The start or the end of a sitting: the sound if the signal chimes, the vibration if it vibrates. */
export const signal = (cue: SittingCue): void => {
  if (signalChimes(cue.signal)) playSound(cue.sound);
  if (signalVibrates(cue.signal)) vibrate();
};

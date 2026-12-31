// Reads the code of the other device from the camera, or from a photo, with a JavaScript decoder on canvas frames: it
// works where BarcodeDetector does not (iOS Safari, Firefox). Only the page's own camera is used; the frames stay here.
import { readBitmap } from './qr-codec';
import type { CameraProblem } from './sync-texts';

/** A frame is read at this size at most: the decoder is slow on large pictures, and a code is large in them. */
const MAX_SIDE = 640;
/** A pause between two frames read. */
const FRAME_MS = 120;

/** What a failed camera request means: the names are those of the browser's DOMException. */
export const cameraProblemOf = (failureName: string): CameraProblem => {
  switch (failureName) {
    case 'NotAllowedError':
    case 'SecurityError':
      return 'denied';
    case 'NotFoundError':
    case 'DevicesNotFoundError':
    case 'OverconstrainedError':
      return 'missing';
    case 'NotSupportedError':
    case 'TypeError':
      return 'unsupported';
    default:
      return 'failed';
  }
};

/** Whether the page may ask for the camera here: a secure page with the API. */
export const cameraSupported = (): boolean =>
  typeof window !== 'undefined' && window.isSecureContext && !!navigator.mediaDevices?.getUserMedia;

const canvasOf = (width: number, height: number): CanvasRenderingContext2D => {
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const context = canvas.getContext('2d', { willReadFrequently: true });
  if (!context) throw new DOMException('No canvas', 'NotSupportedError');
  return context;
};

/** The scale that brings [width] x [height] to at most MAX_SIDE. */
const fit = (width: number, height: number): { width: number; height: number } => {
  const scale = Math.min(1, MAX_SIDE / Math.max(width, height));
  return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) };
};

/**
 * Plays the camera into [video] and calls [onCode] with the first code it reads; then the camera is off. Returns how to
 * stop it sooner. Rejects with the camera's failure, whose `name` says what went wrong (see cameraProblemOf).
 */
export const startCamera = async (video: HTMLVideoElement, onCode: (text: string) => void): Promise<() => void> => {
  const stream = await navigator.mediaDevices.getUserMedia({
    video: { facingMode: { ideal: 'environment' } },
    audio: false,
  });
  let stopped = false;
  let busy = false;
  const stop = (): void => {
    if (stopped) return;
    stopped = true;
    clearInterval(timer);
    stream.getTracks().forEach((track) => track.stop());
    video.srcObject = null;
  };
  video.srcObject = stream;
  await video.play().catch(() => undefined);

  const scan = async (): Promise<void> => {
    if (stopped || busy || video.readyState < video.HAVE_CURRENT_DATA || video.videoWidth === 0) return;
    busy = true;
    try {
      const size = fit(video.videoWidth, video.videoHeight);
      const context = canvasOf(size.width, size.height);
      context.drawImage(video, 0, 0, size.width, size.height);
      const { data, width, height } = context.getImageData(0, 0, size.width, size.height);
      const text = await readBitmap({ data, width, height });
      if (text !== null && !stopped) {
        stop();
        onCode(text);
      }
    } catch (failure) {
      console.error(failure);
    } finally {
      busy = false;
    }
  };
  const timer = setInterval(() => void scan(), FRAME_MS);
  return stop;
};

/** The code in a photo the user chose, or `null` when the picture has none. Rejects when the picture cannot be read. */
export const readPhoto = async (file: Blob): Promise<string | null> => {
  const picture = await createImageBitmap(file);
  try {
    const size = fit(picture.width, picture.height);
    const context = canvasOf(size.width, size.height);
    context.drawImage(picture, 0, 0, size.width, size.height);
    const { data, width, height } = context.getImageData(0, 0, size.width, size.height);
    return await readBitmap({ data, width, height });
  } finally {
    picture.close();
  }
};

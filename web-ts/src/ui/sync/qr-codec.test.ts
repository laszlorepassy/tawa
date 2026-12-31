import { describe, expect, it } from 'vitest';
import { codeOf, newSecret } from '../../sync/cipher';
import { type Bitmap, QUIET_ZONE, matrixPath, makeMatrix, readBitmap, toBitmap } from './qr-codec';

/** A camera frame: the code on a grey wall, at an offset, as a camera sees a code held up to it. */
const inFrame = (code: Bitmap, width: number, height: number, x: number, y: number): Bitmap => {
  const data = new Uint8ClampedArray(width * height * 4).fill(128);
  for (let i = 3; i < data.length; i += 4) data[i] = 255;
  for (let row = 0; row < code.height; row++) {
    for (let column = 0; column < code.width; column++) {
      const from = (row * code.width + column) * 4;
      const to = ((y + row) * width + x + column) * 4;
      data.set(code.data.subarray(from, from + 3), to);
    }
  }
  return { data, width, height };
};

/** The colours turned round, as a code shown light on dark is. */
const inverted = (bitmap: Bitmap): Bitmap => {
  const data = Uint8ClampedArray.from(bitmap.data);
  for (let i = 0; i < data.length; i += 4) {
    data[i] = 255 - data[i]!;
    data[i + 1] = 255 - data[i + 1]!;
    data[i + 2] = 255 - data[i + 2]!;
  }
  return { ...bitmap, data };
};

describe('QR codes of the sync', () => {
  it('reads back the code it was made from', async () => {
    const text = codeOf(newSecret());
    const bitmap = toBitmap(await makeMatrix(text), 4);
    expect(await readBitmap(bitmap)).toBe(text);
  });

  it('reads the code in a camera frame, where it is small and not in the corner', async () => {
    const text = codeOf(newSecret());
    const code = toBitmap(await makeMatrix(text), 4);
    const frame = inFrame(code, 640, 480, 200, 80);
    expect(await readBitmap(frame)).toBe(text);
  });

  it('reads a code that is light on dark', async () => {
    const text = codeOf(newSecret());
    const code = toBitmap(await makeMatrix(text), 4);
    expect(await readBitmap(inverted(inFrame(code, 640, 480, 180, 60)))).toBe(text);
  });

  it('finds no code in a frame without one', async () => {
    const blank: Bitmap = { data: new Uint8ClampedArray(320 * 240 * 4).fill(200), width: 320, height: 240 };
    expect(await readBitmap(blank)).toBeNull();
  });

  it('makes a square matrix with the finder pattern in its corner', async () => {
    const matrix = await makeMatrix(codeOf(newSecret()));
    expect(matrix.length).toBeGreaterThanOrEqual(21);
    expect(matrix.every((line) => line.length === matrix.length)).toBe(true);
    expect(matrix[0]![0]).toBe(true);
  });

  it('gives the picture of a code its quiet zone', () => {
    const bitmap = toBitmap([[true]], 3);
    expect(bitmap.width).toBe((1 + 2 * QUIET_ZONE) * 3);
    expect(bitmap.height).toBe(bitmap.width);
    expect(bitmap.data[(QUIET_ZONE * 3 * bitmap.width + QUIET_ZONE * 3) * 4]).toBe(0);
    expect(bitmap.data[0]).toBe(255);
  });

  it('draws one run of dark modules per line in its SVG path', () => {
    expect(
      matrixPath([
        [true, true],
        [false, true],
      ]),
    ).toBe(`M${QUIET_ZONE} ${QUIET_ZONE}h2v1h-2zM${QUIET_ZONE + 1} ${QUIET_ZONE + 1}h1v1h-1z`);
  });
});

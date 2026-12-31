// The QR codes of the sync, as pure logic: a code becomes a matrix of modules, the matrix a picture of pixels, and a
// picture of pixels (a camera frame, a photo) the text it holds. The two libraries are loaded when a code is first shown
// or read, so the page does not carry them until the sync screens are used; the service worker keeps their chunks.

/** Dark modules are `true`. */
export type Matrix = boolean[][];

/** RGBA pixels, row by row, as ImageData has them. */
export interface Bitmap {
  data: Uint8ClampedArray;
  width: number;
  height: number;
}

/** The light border around a code, in modules: the readers need it. */
export const QUIET_ZONE = 4;

/** The modules of a code for [text]. Error correction M, the size the text needs. */
export const makeMatrix = async (text: string): Promise<Matrix> => {
  const { default: qrcode } = await import('qrcode-generator');
  const qr = qrcode(0, 'M');
  qr.addData(text);
  qr.make();
  const count = qr.getModuleCount();
  return Array.from({ length: count }, (_, row) => Array.from({ length: count }, (_, column) => qr.isDark(row, column)));
};

/** The picture of [matrix] with its quiet zone, [scale] pixels to a module. White is opaque. */
export const toBitmap = (matrix: Matrix, scale = 4): Bitmap => {
  const side = (matrix.length + 2 * QUIET_ZONE) * scale;
  const data = new Uint8ClampedArray(side * side * 4).fill(255);
  matrix.forEach((line, row) =>
    line.forEach((dark, column) => {
      if (!dark) return;
      for (let y = 0; y < scale; y++) {
        for (let x = 0; x < scale; x++) {
          const at = ((row + QUIET_ZONE) * scale + y) * side + (column + QUIET_ZONE) * scale + x;
          data[at * 4] = 0;
          data[at * 4 + 1] = 0;
          data[at * 4 + 2] = 0;
        }
      }
    }),
  );
  return { data, width: side, height: side };
};

/** The text of the code in [bitmap], or `null` when there is none. Dark on light and light on dark are both read. */
export const readBitmap = async (bitmap: Bitmap): Promise<string | null> => {
  const { default: jsQR } = await import('jsqr');
  return jsQR(bitmap.data, bitmap.width, bitmap.height, { inversionAttempts: 'attemptBoth' })?.data ?? null;
};

/** The path of [matrix] for an SVG of the size `matrix.length + 2 * QUIET_ZONE`: one run of dark modules per line. */
export const matrixPath = (matrix: Matrix): string => {
  let path = '';
  matrix.forEach((line, row) => {
    let column = 0;
    while (column < line.length) {
      if (!line[column]) {
        column++;
        continue;
      }
      const start = column;
      while (column < line.length && line[column]) column++;
      path += `M${start + QUIET_ZONE} ${row + QUIET_ZONE}h${column - start}v1h-${column - start}z`;
    }
  });
  return path;
};

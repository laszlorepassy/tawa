// Colour, text size and theme choice of the app, ported from core/ui/theme and core/ui/TextSize.kt.
// Colours are ARGB ints (signed 32-bit, as the database stores them). CSS custom properties are in theme.css.

// --- Colour basics ---------------------------------------------------------------------------------

export const argb = (value: number): number => value | 0;

/** `#rrggbb` to opaque ARGB. */
export const parseHex = (hex: string): number => argb(0xff000000 | parseInt(hex.slice(1), 16));

/** ARGB to `#rrggbb`, ignoring alpha. */
export const toHex = (value: number): string => `#${(value & 0xffffff).toString(16).padStart(6, '0')}`;

export const BLACK = argb(0xff000000);
export const WHITE = argb(0xffffffff);

const channels = (value: number): [number, number, number] => [
  ((value >> 16) & 0xff) / 255,
  ((value >> 8) & 0xff) / 255,
  (value & 0xff) / 255,
];

// WCAG 2.1 relative luminance and contrast ratio.
const linear = (v: number): number => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);

export function relativeLuminance(value: number): number {
  const [r, g, b] = channels(value);
  return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);
}

/** WCAG 2.1 contrast ratio, `1..21`. Symmetric. */
export function contrastRatio(a: number, b: number): number {
  const la = relativeLuminance(a);
  const lb = relativeLuminance(b);
  return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
}

/** Black or white, whichever is more legible on [value]. */
export function contrastingInk(value: number): number {
  return contrastRatio(value, BLACK) >= contrastRatio(value, WHITE) ? BLACK : WHITE;
}

/** The ratio [contrastingInk] achieves on [value]. */
export function contrastingInkRatio(value: number): number {
  return Math.max(contrastRatio(value, BLACK), contrastRatio(value, WHITE));
}

// --- HSV ---------------------------------------------------------------------------------------------

export interface Hsv {
  hue: number;
  saturation: number;
  value: number;
}

const wrapHue = (hue: number): number => ((hue % 360) + 360) % 360;
const byte = (channel: number): number => Math.min(255, Math.max(0, Math.round(channel * 255)));

/** Opaque ARGB of an HSV colour. Out-of-range components are normalised. */
export function hsvToArgb({ hue, saturation, value }: Hsv): number {
  const h = wrapHue(hue);
  const s = Math.min(1, Math.max(0, saturation));
  const v = Math.min(1, Math.max(0, value));
  const sector = h / 60;
  const chroma = v * s;
  const second = chroma * (1 - Math.abs((sector % 2) - 1));
  const match = v - chroma;
  const [r, g, b] = (
    [
      [chroma, second, 0],
      [second, chroma, 0],
      [0, chroma, second],
      [0, second, chroma],
      [second, 0, chroma],
      [chroma, 0, second],
    ] as const
  )[Math.trunc(sector)] ?? [chroma, 0, second];
  return argb(0xff000000 | (byte(r + match) << 16) | (byte(g + match) << 8) | byte(b + match));
}

/** The inverse of [hsvToArgb]. A grey has hue and saturation 0. */
export function hsvOf(value: number): Hsv {
  const [r, g, b] = channels(value);
  const max = Math.max(r, g, b);
  const chroma = max - Math.min(r, g, b);
  let hue = 0;
  if (chroma !== 0) {
    if (max === r) hue = 60 * (((g - b) / chroma) % 6);
    else if (max === g) hue = 60 * ((b - r) / chroma + 2);
    else hue = 60 * ((r - g) / chroma + 4);
  }
  return { hue: wrapHue(hue), saturation: max === 0 ? 0 : chroma / max, value: max };
}

// --- Colour schemes (GreenScheme.kt) -----------------------------------------------------------------

export const LIGHT_SCHEME = {
  primary: '#00582d', onPrimary: '#ffffff', primaryContainer: '#a5f4bd', onPrimaryContainer: '#00391b',
  inversePrimary: '#89d7a2', secondary: '#45604d', onSecondary: '#ffffff', secondaryContainer: '#ccead4',
  onSecondaryContainer: '#213a29', tertiary: '#02636d', onTertiary: '#ffffff', tertiaryContainer: '#a4effa',
  onTertiaryContainer: '#003b42', background: '#f2fcf5', onBackground: '#161d18', surface: '#f2fcf5',
  onSurface: '#161d18', surfaceVariant: '#d6e7da', onSurfaceVariant: '#3c4a40', surfaceTint: '#00582d',
  inverseSurface: '#2b322d', inverseOnSurface: '#eaf3ec', error: '#c0000a', onError: '#ffffff',
  errorContainer: '#fedbd2', onErrorContainer: '#680300', outline: '#67766b', outlineVariant: '#bacbbe',
  scrim: '#000100', surfaceBright: '#f2fcf5', surfaceDim: '#d3dcd5', surfaceContainer: '#e7f0e9',
  surfaceContainerHigh: '#e1eae3', surfaceContainerHighest: '#dbe5de', surfaceContainerLow: '#ecf6ef',
  surfaceContainerLowest: '#ffffff',
};

export const DARK_SCHEME = {
  primary: '#89d7a2', onPrimary: '#00391b', primaryContainer: '#00522a', onPrimaryContainer: '#a5f4bd',
  inversePrimary: '#00582d', secondary: '#b0ceb8', onSecondary: '#1d3625', secondaryContainer: '#334c3b',
  onSecondaryContainer: '#ccead4', tertiary: '#88d2dd', onTertiary: '#00363d', tertiaryContainer: '#014f57',
  onTertiaryContainer: '#a4effa', background: '#0d150f', onBackground: '#dbe5de', surface: '#0d150f',
  onSurface: '#dbe5de', surfaceVariant: '#3c4a40', onSurfaceVariant: '#bacbbe', surfaceTint: '#89d7a2',
  inverseSurface: '#dbe5de', inverseOnSurface: '#2b322d', error: '#ffb4a4', onError: '#680300',
  errorContainer: '#940004', onErrorContainer: '#fedbd2', outline: '#859589', outlineVariant: '#3c4a40',
  scrim: '#000100', surfaceBright: '#343b35', surfaceDim: '#0d150f', surfaceContainer: '#1a211c',
  surfaceContainerHigh: '#252c26', surfaceContainerHighest: '#2f3631', surfaceContainerLow: '#161d18',
  surfaceContainerLowest: '#061109',
};

// --- Practice colours (PracticeColor.kt, PracticePalette.kt) -----------------------------------------

export const PRACTICE_COLORS = {
  SAGE: argb(0xff78916a), BLUE: argb(0xff6d8fa7), SAND: argb(0xffd19774), CLAY: argb(0xfff07983),
  LAVENDER: argb(0xff7c76a0), TEAL: argb(0xff0cb590), OLIVE: argb(0xffc6b07c), ROSE: argb(0xffea77b9),
  INDIGO: argb(0xff8d99fa), LIME: argb(0xff7da94d), TAN: argb(0xffde894d), GREY: argb(0xffa69d93),
  BLUSH: argb(0xffe5a19d), ROSEWOOD: argb(0xffa6696d), BRICK: argb(0xffba5f58), OAT: argb(0xffa07059),
  UMBER: argb(0xffb26a42), LINEN: argb(0xffbb9938), STONE: argb(0xff988666), MOSS: argb(0xff957435),
  LEAF: argb(0xffa3b87e), FOREST: argb(0xff65833d), AQUA: argb(0xff6cbfaa), SLATE: argb(0xff609287),
  PINE: argb(0xff068973), SKY: argb(0xff6eb9ed), DENIM: argb(0xff0881c2), LILAC: argb(0xffafabe0),
  IRIS: argb(0xff7672ba), ORCHID: argb(0xffe49bbc), PLUM: argb(0xffa17c8d), MAUVE: argb(0xffb75f86),
} as const;

export type PracticeColorName = keyof typeof PRACTICE_COLORS;

/** The palette before the monastery colours: a practice that has one of these is shown in the colour of the same name. */
const FORMER_COLORS: Record<PracticeColorName, number> = {
  SAGE: argb(0xff7fa889),
  BLUE: argb(0xff7d9cc4),
  SAND: argb(0xffc4a77a),
  CLAY: argb(0xffc48a7d),
  LAVENDER: argb(0xffa98bb8),
  TEAL: argb(0xff6fa6a6),
  OLIVE: argb(0xffb5b072),
  ROSE: argb(0xffc2879f),
  INDIGO: argb(0xff8f94c9),
  LIME: argb(0xff9cb87a),
  TAN: argb(0xffb89a80),
  GREY: argb(0xff9aa0a8),
  BLUSH: argb(0xffd4a7a7),
  ROSEWOOD: argb(0xff9e8282),
  BRICK: argb(0xffa66565),
  OAT: argb(0xffbdb1a6),
  UMBER: argb(0xff8f7357),
  LINEN: argb(0xffa9ad89),
  STONE: argb(0xff848773),
  MOSS: argb(0xff808752),
  LEAF: argb(0xff78c479),
  FOREST: argb(0xff578f58),
  AQUA: argb(0xff73bdaa),
  SLATE: argb(0xff697b80),
  PINE: argb(0xff4e8073),
  SKY: argb(0xff8fb6cc),
  DENIM: argb(0xff697796),
  LILAC: argb(0xffb386db),
  IRIS: argb(0xff786eb5),
  ORCHID: argb(0xffdb86c6),
  PLUM: argb(0xffa66596),
  MAUVE: argb(0xff8f6d86),
};
const CURRENT_OF_FORMER = new Map<number, number>(
  (Object.keys(FORMER_COLORS) as PracticeColorName[]).map((name) => [FORMER_COLORS[name], PRACTICE_COLORS[name]]),
);

/** The colour a stored one is shown as; the stored value itself is not rewritten. */
export const currentColor = (value: number): number => CURRENT_OF_FORMER.get(value) ?? value;

/** The picker grid: four rows of eight; a column is a family of hues, darker downwards. */
export const PRACTICE_ROWS: PracticeColorName[][] = [
  ['BLUSH', 'SAND', 'OLIVE', 'LEAF', 'AQUA', 'SKY', 'LILAC', 'ORCHID'],
  ['CLAY', 'TAN', 'LINEN', 'LIME', 'TEAL', 'GREY', 'INDIGO', 'ROSE'],
  ['ROSEWOOD', 'OAT', 'STONE', 'SAGE', 'SLATE', 'BLUE', 'LAVENDER', 'PLUM'],
  ['BRICK', 'UMBER', 'MOSS', 'FOREST', 'PINE', 'DENIM', 'IRIS', 'MAUVE'],
];
export const PRACTICE_ORDERED: PracticeColorName[] = PRACTICE_ROWS.flat();
export const PRACTICE_ARGB: number[] = PRACTICE_ORDERED.map((name) => PRACTICE_COLORS[name]);

/** A new practice's colour. */
export const PRACTICE_DEFAULT = PRACTICE_COLORS.BLUE;

/** Whether [value] is one of the presets and not a colour mixed by an earlier version. */
export const isPracticePreset = (value: number): boolean => PRACTICE_ARGB.includes(value);

/** The i18n key of a preset's name for a screen reader, as in texts.json. */
export const practiceColorLabelKey = (name: PracticeColorName): string => `practice_color_${name.toLowerCase()}`;

/** The colour as a background: a dark screen takes it 45% towards black. */
export function practiceFill(value: number, surface: number): number {
  const dark = relativeLuminance(surface) <= 0.18;
  const shade = dark ? 0.55 : 1;
  const [r, g, b] = channels(currentColor(value));
  return argb(0xff000000 | (byte(r * shade) << 16) | (byte(g * shade) << 8) | byte(b * shade));
}

/** A practice's stored colour painted on [ground]: the same hue, moved until it keeps 3:1. */
export function practiceColorOn(value: number, ground: number): number {
  const GRAPHIC_CONTRAST = 3;
  const ROUNDING_MARGIN = 1.03;
  const stored = hsvOf(currentColor(value));
  const groundLuminance = relativeLuminance(ground);
  const onLight = groundLuminance > 0.18;
  const painted = onLight ? { ...stored, value: stored.value * 0.72 } : stored;
  const color = hsvToArgb(painted);
  if (contrastRatio(color, ground) >= GRAPHIC_CONTRAST) return color;
  // A little over the floor, because the solved colour is rounded to bytes.
  const floor = GRAPHIC_CONTRAST * ROUNDING_MARGIN;
  if (onLight) {
    // The solver brightens away from a dark ground, so the wanted luminance is put against black.
    const target = (groundLuminance + 0.05) / floor / 0.05;
    return solveForContrast(stored.hue, stored.saturation, target, BLACK);
  }
  return solveForContrast(stored.hue, stored.saturation, floor, ground);
}

// --- Custom colours (PracticeColorBand.kt) -----------------------------------------------------------

const BAND_GROUND = argb(0xff141416);
export const CUSTOM_COLOR_FLOOR = 3.6;
const BISECTION_STEPS = 40;

/** The colour of [hue] as the custom picker mixes it; only too-dark blues are made lighter. */
export function customColor(hue: number): number {
  const pure = hsvToArgb({ hue, saturation: 1, value: 1 });
  if (contrastRatio(pure, BAND_GROUND) >= CUSTOM_COLOR_FLOOR) return pure;
  return solveForContrast(hue, 1, CUSTOM_COLOR_FLOOR, BAND_GROUND);
}

/** The ARGB at fixed hue and saturation whose contrast against [ground] is [target]. */
export function solveForContrast(hue: number, saturation: number, target: number, ground: number): number {
  const ratioAt = (s: number, v: number) => contrastRatio(hsvToArgb({ hue, saturation: s, value: v }), ground);
  if (ratioAt(saturation, 1) < target) {
    // Saturation shrinks the contrast at full value, so bisect from the original towards grey.
    let low = 0;
    let high = saturation;
    for (let i = 0; i < BISECTION_STEPS; i++) {
      const mid = (low + high) / 2;
      if (ratioAt(mid, 1) < target) high = mid;
      else low = mid;
    }
    const s = closer(low, high, target, (x) => ratioAt(x, 1));
    return hsvToArgb({ hue, saturation: s, value: 1 });
  }
  // Contrast grows with value, so bisect for the value that reaches the target.
  let low = 0;
  let high = 1;
  for (let i = 0; i < BISECTION_STEPS; i++) {
    const mid = (low + high) / 2;
    if (ratioAt(saturation, mid) < target) low = mid;
    else high = mid;
  }
  const v = closer(low, high, target, (x) => ratioAt(saturation, x));
  return hsvToArgb({ hue, saturation, value: v });
}

/** Of two bracketing values, the one whose ratio is closer to [target]. */
function closer(low: number, high: number, target: number, ratioOf: (x: number) => number): number {
  return Math.abs(ratioOf(low) - target) <= Math.abs(ratioOf(high) - target) ? low : high;
}

// --- Text size (TextSize.kt) -------------------------------------------------------------------------

export const TEXT_SIZE_STANDARD = 100;
export const TEXT_SIZE_STEPS = [70, 80, 90, 100, 115, 130, 150, 175, 200] as const;

/** The percent of a stored text size, or the standard one. */
export function textSizeOf(stored: string | null | undefined): number {
  if (stored == null || !/^[+-]?\d+$/.test(stored)) return TEXT_SIZE_STANDARD;
  return Math.min(TEXT_SIZE_STEPS[TEXT_SIZE_STEPS.length - 1]!, Math.max(TEXT_SIZE_STEPS[0]!, parseInt(stored, 10)));
}

/** The next step down, or [percent] itself at the smallest. */
export function smallerTextSize(percent: number): number {
  return TEXT_SIZE_STEPS.filter((s) => s < percent).at(-1) ?? percent;
}

/** The next step up, or [percent] itself at the largest. */
export function largerTextSize(percent: number): number {
  return TEXT_SIZE_STEPS.find((s) => s > percent) ?? percent;
}

/** The font scale: the system's, changed by [percent], not above 2 unless the system asks for more. */
export function fontScale(system: number, percent: number): number {
  return Math.min((system * percent) / TEXT_SIZE_STANDARD, Math.max(system, 2));
}

/** Sets the root font size, so every rem in the app scales with the text size. */
export function applyTextSize(percent: number): void {
  document.documentElement.style.fontSize = `${percent}%`;
}

// --- Theme choice ------------------------------------------------------------------------------------

/** `null` follows the system setting (prefers-color-scheme). */
export type ThemeChoice = 'light' | 'dark' | null;

export function setTheme(choice: ThemeChoice): void {
  const root = document.documentElement;
  if (choice === null) root.removeAttribute('data-theme');
  else root.setAttribute('data-theme', choice);
}

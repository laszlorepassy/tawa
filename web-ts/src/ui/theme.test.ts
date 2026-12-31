import { describe, expect, it } from 'vitest';
import {
  BLACK,
  CUSTOM_COLOR_FLOOR,
  DARK_SCHEME,
  LIGHT_SCHEME,
  PRACTICE_ARGB,
  PRACTICE_COLORS,
  PRACTICE_DEFAULT,
  PRACTICE_ORDERED,
  PRACTICE_ROWS,
  WHITE,
  contrastRatio,
  contrastingInk,
  contrastingInkRatio,
  customColor,
  fontScale,
  hsvOf,
  hsvToArgb,
  isPracticePreset,
  largerTextSize,
  parseHex,
  practiceColorLabelKey,
  practiceColorOn,
  practiceFill,
  smallerTextSize,
  textSizeOf,
} from './theme';

const TEXT_CONTRAST = 4.5;
const GRAPHIC_CONTRAST = 3;
const CARD_TINT = 0.18;

/** `fg` at [alpha] over an opaque `bg`, as Compose's compositeOver does. */
const over = (fg: number, alpha: number, bg: number): number => {
  const mix = (shift: number) => {
    const f = (fg >> shift) & 0xff;
    const b = (bg >> shift) & 0xff;
    return Math.round(f * alpha + b * (1 - alpha));
  };
  return (0xff000000 | (mix(16) << 16) | (mix(8) << 8) | mix(0)) | 0;
};

/** CIE76 distance, as the Kotlin palette test measures it. */
const deltaE = (a: number, b: number): number => {
  const lab = (value: number) => {
    const lin = (shift: number) => {
      const v = ((value >> shift) & 0xff) / 255;
      return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
    };
    const r = lin(16);
    const g = lin(8);
    const bl = lin(0);
    const x = (0.4124 * r + 0.3576 * g + 0.1805 * bl) / 0.95047;
    const y = 0.2126 * r + 0.7152 * g + 0.0722 * bl;
    const z = (0.0193 * r + 0.1192 * g + 0.9505 * bl) / 1.08883;
    const f = (t: number) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116);
    const fx = f(x);
    const fy = f(y);
    const fz = f(z);
    return [116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)];
  };
  const [l1, a1, b1] = lab(a);
  const [l2, a2, b2] = lab(b);
  return Math.hypot(l1! - l2!, a1! - a2!, b1! - b2!);
};

const SCHEMES = { light: LIGHT_SCHEME, dark: DARK_SCHEME } as const;
const hex = (scheme: Record<string, string>, role: string) => parseHex(scheme[role]!);

describe('colour schemes (GreenScheme)', () => {
  it('text is readable on every ground it is drawn on', () => {
    for (const [name, scheme] of Object.entries(SCHEMES)) {
      const pairs: [string, string][] = [
        ['onPrimary', 'primary'], ['onPrimaryContainer', 'primaryContainer'],
        ['onSecondary', 'secondary'], ['onSecondaryContainer', 'secondaryContainer'],
        ['onTertiary', 'tertiary'], ['onTertiaryContainer', 'tertiaryContainer'],
        ['onError', 'error'], ['onErrorContainer', 'errorContainer'],
        ['inverseOnSurface', 'inverseSurface'], ['inversePrimary', 'inverseSurface'],
        ['onSurface', 'surfaceContainerHighest'], ['onSurfaceVariant', 'surfaceContainerHighest'],
        ['primary', 'surface'], ['primary', 'surfaceContainerHigh'], ['error', 'surface'],
      ];
      pairs.forEach(([text, ground], index) => {
        const ratio = contrastRatio(hex(scheme, text), hex(scheme, ground));
        expect(ratio, `${name} pair ${index} (${text} on ${ground})`).toBeGreaterThanOrEqual(TEXT_CONTRAST);
      });
    }
  });

  it('every practice colour can be seen on both schemes', () => {
    const customs = Array.from({ length: 360 }, (_, hue) => customColor(hue));
    const extremes = [BLACK, WHITE];
    for (const [name, scheme] of Object.entries(SCHEMES)) {
      for (const argb of [...PRACTICE_ARGB, ...customs, ...extremes]) {
        for (const ground of [hex(scheme, 'surface'), hex(scheme, 'surfaceContainer')]) {
          const ratio = contrastRatio(practiceColorOn(argb, hex(scheme, 'surfaceContainer')), ground);
          expect(ratio, `${argb} on ${name}`).toBeGreaterThanOrEqual(GRAPHIC_CONTRAST);
        }
      }
    }
  });

  it('text is readable on a card and a button of any custom colour', () => {
    for (const [name, scheme] of Object.entries(SCHEMES)) {
      const ground = hex(scheme, 'surfaceContainer');
      for (let hue = 0; hue < 360; hue++) {
        const color = practiceColorOn(customColor(hue), ground);
        const card = over(color, CARD_TINT, ground);
        for (const text of ['onSurface', 'onSurfaceVariant']) {
          const ratio = contrastRatio(hex(scheme, text), card);
          expect(ratio, `hue ${hue} ${text} on ${name}`).toBeGreaterThanOrEqual(TEXT_CONTRAST);
        }
        expect(contrastingInkRatio(color), `button of hue ${hue} on ${name}`).toBeGreaterThanOrEqual(TEXT_CONTRAST);
      }
    }
  });
});

describe('practice palette (PracticePalette)', () => {
  it('offers thirty-two distinct colours', () => {
    expect(PRACTICE_ARGB).toHaveLength(32);
    expect(new Set(PRACTICE_ARGB).size).toBe(PRACTICE_ARGB.length);
  });

  it('no two offered colours read as one colour', () => {
    let worst = Number.MAX_VALUE;
    let worstPair = '';
    PRACTICE_ORDERED.forEach((a, i) => {
      PRACTICE_ORDERED.slice(i + 1).forEach((b) => {
        const delta = deltaE(PRACTICE_COLORS[a], PRACTICE_COLORS[b]);
        if (delta < worst) {
          worst = delta;
          worstPair = `${a}/${b}`;
        }
      });
    });
    expect(worst, worstPair).toBeGreaterThanOrEqual(10);
  });

  it('the grid is four rows of eight with every colour once', () => {
    expect(PRACTICE_ROWS.map((row) => row.length)).toEqual([8, 8, 8, 8]);
    expect([...PRACTICE_ORDERED].sort()).toEqual(Object.keys(PRACTICE_COLORS).sort());
  });

  it('every preset is fully opaque', () => {
    for (const argb of PRACTICE_ARGB) expect(argb >>> 24).toBe(0xff);
  });

  it('every preset clears the non-text floor on the dark surfaces', () => {
    const surfaces = [DARK_SCHEME.background, DARK_SCHEME.surfaceContainer, DARK_SCHEME.surfaceContainerHigh];
    for (const argb of PRACTICE_ARGB) {
      for (const surface of surfaces) {
        expect(contrastRatio(argb, parseHex(surface))).toBeGreaterThanOrEqual(GRAPHIC_CONTRAST);
      }
    }
  });

  it('every preset stays under the muted ceiling', () => {
    for (const argb of PRACTICE_ARGB) {
      expect(contrastRatio(argb, parseHex(DARK_SCHEME.background))).toBeLessThanOrEqual(9);
    }
  });

  it('distinguishes a preset from a custom colour', () => {
    expect(isPracticePreset(PRACTICE_DEFAULT)).toBe(true);
    expect(isPracticePreset(parseHex('#ff9fa8'))).toBe(false); // a retired pastel red
    expect(isPracticePreset(parseHex('#4caf50'))).toBe(false); // a retired legible green
  });

  it('gives each preset its label key', () => {
    expect(practiceColorLabelKey('SAGE')).toBe('practice_color_sage');
    expect(practiceColorLabelKey('MAUVE')).toBe('practice_color_mauve');
  });

  it('fills a dark screen 45% towards black and keeps a light one', () => {
    const sage = PRACTICE_COLORS.SAGE;
    expect(practiceFill(sage, parseHex(DARK_SCHEME.surface))).not.toBe(sage);
    expect(practiceFill(sage, parseHex(LIGHT_SCHEME.surface))).toBe(sage);
  });
});

describe('contrasting ink (ContrastingInk)', () => {
  it('a light swatch takes a dark tick and a dark swatch a light one', () => {
    expect(contrastingInk(parseHex('#ffeb3b'))).toBe(BLACK);
    expect(contrastingInk(WHITE)).toBe(BLACK);
    expect(contrastingInk(parseHex('#1a237e'))).toBe(WHITE);
    expect(contrastingInk(BLACK)).toBe(WHITE);
  });

  it('every offered preset takes a black tick that clears the text floor', () => {
    for (const argb of PRACTICE_ARGB) {
      expect(contrastingInk(argb)).toBe(BLACK);
      expect(contrastingInkRatio(argb)).toBeGreaterThanOrEqual(TEXT_CONTRAST);
    }
  });

  it('no colour in the sRGB cube pushes the tick below the guaranteed floor', () => {
    const steps = [0, 17, 34, 51, 68, 85, 102, 119, 136, 153, 170, 187, 204, 221, 238, 255];
    let worst = Number.MAX_VALUE;
    for (const r of steps) for (const g of steps) for (const b of steps) {
      worst = Math.min(worst, contrastingInkRatio(0xff000000 | (r << 16) | (g << 8) | b));
    }
    expect(worst).toBeGreaterThanOrEqual(4.58);
    expect(4.58).toBeGreaterThanOrEqual(GRAPHIC_CONTRAST);
  });
});

describe('custom colours (PracticeColorBand)', () => {
  it('lemon yellow and the other pure colours can be chosen', () => {
    const pure: [number, number][] = [
      [0, 0xffff0000], [60, 0xffffff00], [120, 0xff00ff00], [180, 0xff00ffff], [300, 0xffff00ff],
    ];
    for (const [hue, value] of pure) expect(customColor(hue), `hue ${hue}`).toBe(value | 0);
  });

  it('a blue is only made lighter', () => {
    const blue = hsvOf(customColor(240));
    expect(blue.hue).toBeCloseTo(240, 0);
    expect(blue.value).toBeCloseTo(1, 6);
  });

  it('every custom colour can be seen on a dark ground and is painted there as it is', () => {
    const ground = parseHex('#141416');
    for (let hue = 0; hue < 360; hue++) {
      const value = customColor(hue);
      expect(contrastRatio(value, ground), `hue ${hue}`).toBeGreaterThanOrEqual(CUSTOM_COLOR_FLOOR - 0.1);
      expect(practiceColorOn(value, parseHex(DARK_SCHEME.surfaceContainer)), `hue ${hue}`).toBe(value);
    }
  });
});

describe('HSV (Hsv)', () => {
  it('the primaries land on their expected hues', () => {
    expect(hsvToArgb({ hue: 0, saturation: 1, value: 1 })).toBe(0xffff0000 | 0);
    expect(hsvToArgb({ hue: 120, saturation: 1, value: 1 })).toBe(0xff00ff00 | 0);
    expect(hsvToArgb({ hue: 240, saturation: 1, value: 1 })).toBe(0xff0000ff | 0);
  });

  it('zero saturation is greyscale and zero value is black', () => {
    expect(hsvToArgb({ hue: 120, saturation: 0, value: 1 })).toBe(WHITE);
    expect(hsvToArgb({ hue: 120, saturation: 1, value: 0 })).toBe(BLACK);
  });

  it('every offered preset survives a round trip', () => {
    for (const argb of PRACTICE_ARGB) expect(hsvToArgb(hsvOf(argb))).toBe(argb);
  });

  it('an arbitrary custom colour survives a round trip', () => {
    for (const value of [0xff3d2b1f, 0xff7f7f7f, 0xff012345, 0xfffedcba, 0xff00ff7f]) {
      expect(hsvToArgb(hsvOf(value | 0))).toBe(value | 0);
    }
  });

  it('alpha is always opaque, whatever went in', () => {
    expect(hsvToArgb(hsvOf(0x00123456)) >>> 24).toBe(0xff);
    expect(hsvToArgb({ hue: 240, saturation: 0.5, value: 0.5 }) >>> 24).toBe(0xff);
  });

  it('out-of-range components are normalised rather than rejected', () => {
    expect(hsvToArgb({ hue: 360, saturation: 1, value: 1 })).toBe(hsvToArgb({ hue: 0, saturation: 1, value: 1 }));
    expect(hsvToArgb({ hue: -360, saturation: 1, value: 1 })).toBe(hsvToArgb({ hue: 0, saturation: 1, value: 1 }));
    expect(hsvToArgb({ hue: 240, saturation: 1.4, value: 1.4 })).toBe(hsvToArgb({ hue: 240, saturation: 1, value: 1 }));
  });

  it('a grey reports no hue and no saturation', () => {
    const grey = hsvOf(0xff808080 | 0);
    expect(grey.hue).toBe(0);
    expect(grey.saturation).toBe(0);
    expect(grey.value).toBeGreaterThan(0);
  });
});

describe('text size (TextSize)', () => {
  it('the stored size is read within the steps', () => {
    expect(textSizeOf(null)).toBe(100);
    expect(textSizeOf('large')).toBe(100);
    expect(textSizeOf('150')).toBe(150);
    expect(textSizeOf('1')).toBe(70);
    expect(textSizeOf('900')).toBe(200);
  });

  it('the steps stop at the ends', () => {
    expect(smallerTextSize(100)).toBe(90);
    expect(largerTextSize(100)).toBe(115);
    expect(smallerTextSize(70)).toBe(70);
    expect(largerTextSize(200)).toBe(200);
  });

  it("the system's scale is kept and the sum is limited", () => {
    expect(fontScale(1, 150)).toBe(1.5);
    expect(fontScale(1.5, 200)).toBe(2);
    expect(fontScale(2.5, 130)).toBe(2.5);
    expect(fontScale(2.5, 70)).toBe(1.75);
  });
});

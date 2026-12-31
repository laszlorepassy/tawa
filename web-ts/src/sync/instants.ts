// Instants as the Kotlin app writes and reads them (kotlin.time.Instant): ISO text, milliseconds only when there are some.

/** Milliseconds since 1970 of an ISO instant; fractions finer than a millisecond are cut, as the apps keep them. */
export const parseInstant = (text: string): number => {
  const ms = Date.parse(text.replace(/(\.\d{3})\d+/, '$1'));
  if (Number.isNaN(ms)) throw new Error(`Not an instant: ${text}`);
  return ms;
};

/**
 * The setup key of a practice: its creation exactly as stored, which is `createdAt.toString()` in the Kotlin app (the
 * `Practice.setupKey`). Not cut to milliseconds: a text of 7 or 9 fraction digits is the key as it is.
 */
export const setupKeyOf = (createdAt: string): string => createdAt;

const ONE_DAY_MS = 86_400_000;
export const addOneDay = (ms: number): number => ms + ONE_DAY_MS;

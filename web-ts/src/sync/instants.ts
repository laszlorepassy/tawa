// Instants as the Kotlin app writes and reads them (kotlin.time.Instant): ISO text, milliseconds only when there are some.

/** Milliseconds since 1970 of an ISO instant; fractions finer than a millisecond are cut, as the apps keep them. */
export const parseInstant = (text: string): number => {
  const ms = Date.parse(text.replace(/(\.\d{3})\d+/, '$1'));
  if (Number.isNaN(ms)) throw new Error(`Not an instant: ${text}`);
  return ms;
};

/** The text of an instant as Kotlin's `Instant.toString()` gives it. */
export const instantText = (ms: number): string => {
  const iso = new Date(ms).toISOString();
  return ms % 1000 === 0 ? iso.replace('.000Z', 'Z') : iso;
};

/** The setup key of a practice: its creation, in the form every device writes. */
export const setupKeyOf = (createdAt: string): string => instantText(parseInstant(createdAt));

const ONE_DAY_MS = 86_400_000;
export const addOneDay = (ms: number): number => ms + ONE_DAY_MS;

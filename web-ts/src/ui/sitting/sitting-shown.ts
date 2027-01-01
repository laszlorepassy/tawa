// Whether the sitting screen is shown. Between a sitting's end and its outcome being set, the sitting is already gone
// while it is recorded (`settling`): the screen must stay up then, or the app shows for a moment under it.
export const isSittingShown = (state: { sitting: object | null; outcome: object | null; settling: boolean }): boolean =>
  state.sitting !== null || state.outcome !== null || state.settling;

/**
 * The text left over the screen when a sitting ends: the closing prayer stays if it is open, and opens if it has not yet
 * been shown. Once the owner has closed it, it does not come back by itself; its link on the screen opens it.
 */
export const textAtEnd = (state: {
  open: 'OPENING' | 'DEDICATION' | null;
  dedicationShown: boolean;
  hasDedication: boolean;
}): 'DEDICATION' | null =>
  state.open === 'DEDICATION' || (!state.dedicationShown && state.hasDedication) ? 'DEDICATION' : null;

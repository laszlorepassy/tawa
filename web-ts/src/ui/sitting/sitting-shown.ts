// Whether the sitting screen is shown. Between a sitting's end and its outcome being set, the sitting is already gone
// while it is recorded (`settling`): the screen must stay up then, or the app shows for a moment under it.
export const isSittingShown = (state: { sitting: object | null; outcome: object | null; settling: boolean }): boolean =>
  state.sitting !== null || state.outcome !== null || state.settling;

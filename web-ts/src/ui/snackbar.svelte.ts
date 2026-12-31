// The short message at the bottom of the screen, as AppFrame.kt's snackbar: one at a time, gone after a few seconds.
const SHOWN_MS = 4000;

const state = $state({ text: null as string | null });
let timer: ReturnType<typeof setTimeout> | undefined;

export const snackbar = {
  get text(): string | null {
    return state.text;
  },
};

export function showMessage(text: string): void {
  clearTimeout(timer);
  state.text = text;
  timer = setTimeout(() => {
    state.text = null;
  }, SHOWN_MS);
}

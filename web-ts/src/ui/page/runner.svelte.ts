// Runs the changes of the page one at a time: a second request while one is running is dropped, so that a double tap
// writes once. A failure is said, and what was typed stays where it is.
import { t } from '../i18n.svelte';

export interface Runner {
  readonly busy: boolean;
  readonly failure: string | null;
  /** Runs [work]; resolves `true` when it was done. */
  run(work: () => Promise<void>): Promise<boolean>;
  clearFailure(): void;
}

export const createRunner = (): Runner => {
  const state = $state({ busy: false, failure: null as string | null });
  return {
    get busy() {
      return state.busy;
    },
    get failure() {
      return state.failure;
    },
    async run(work) {
      if (state.busy) return false;
      state.busy = true;
      state.failure = null;
      try {
        await work();
        return true;
      } catch (failure) {
        console.error(failure);
        state.failure = t('web_change_failed');
        return false;
      } finally {
        state.busy = false;
      }
    },
    clearFailure() {
      state.failure = null;
    },
  };
};

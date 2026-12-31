<script lang="ts">
  import { DARK_SCHEME, LIGHT_SCHEME, parseHex, practiceColorOn, toHex } from '../theme';

  // The colour of a practice as it is painted on the list: the stored colour, moved until it keeps its contrast.
  let { color, alpha = 1 }: { color: number; alpha?: number } = $props();

  const onLight = $derived(toHex(practiceColorOn(color, parseHex(LIGHT_SCHEME.surfaceContainer))));
  const onDark = $derived(toHex(practiceColorOn(color, parseHex(DARK_SCHEME.surfaceContainer))));
</script>

<span class="dot" style:--on-light={onLight} style:--on-dark={onDark} style:opacity={alpha} aria-hidden="true"></span>

<style>
  .dot {
    display: block;
    flex: none;
    width: var(--dimen-color-dot);
    height: var(--dimen-color-dot);
    border-radius: 50%;
    background: light-dark(var(--on-light), var(--on-dark));
  }
</style>

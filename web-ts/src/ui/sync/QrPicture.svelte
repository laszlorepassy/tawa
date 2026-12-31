<script lang="ts">
  import { QUIET_ZONE, makeMatrix, matrixPath } from './qr-codec';

  // The code as a picture: black on white, also in a dark page, or the other device's camera would not find it.
  let { text, label }: { text: string; label: string } = $props();

  let picture = $state<{ size: number; path: string } | null>(null);

  $effect(() => {
    const value = text;
    let live = true;
    makeMatrix(value).then(
      (matrix) => {
        if (live) picture = { size: matrix.length + 2 * QUIET_ZONE, path: matrixPath(matrix) };
      },
      (failure: unknown) => console.error(failure),
    );
    return () => {
      live = false;
    };
  });
</script>

{#if picture}
  <svg class="picture" role="img" aria-label={label} viewBox="0 0 {picture.size} {picture.size}">
    <rect width={picture.size} height={picture.size} fill="#fff" />
    <path d={picture.path} fill="#000" shape-rendering="crispEdges" />
  </svg>
{/if}

<style>
  .picture {
    display: block;
    width: min(70vw, 280px);
    height: auto;
    margin: 0 auto;
  }
</style>

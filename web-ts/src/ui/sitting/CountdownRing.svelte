<script lang="ts">
  // The ring that empties with the sitting, and the time left in it (CountdownRing.kt). The arc is a fraction of the
  // full circle, so a clock that was set back never overfills it.
  let { fraction, text }: { fraction: number; text: string } = $props();

  const RADIUS = 46;
  const CIRCUMFERENCE = 2 * Math.PI * RADIUS;
  const shown = $derived(Math.min(1, Math.max(0, fraction)));
</script>

<div class="ring">
  <svg viewBox="0 0 100 100" aria-hidden="true">
    <circle class="track" cx="50" cy="50" r={RADIUS} />
    <circle
      class="arc"
      cx="50"
      cy="50"
      r={RADIUS}
      stroke-dasharray={CIRCUMFERENCE}
      stroke-dashoffset={CIRCUMFERENCE * (1 - shown)}
      transform="rotate(-90 50 50)"
    />
  </svg>
  <span class="time" role="timer">{text}</span>
</div>

<style>
  .ring {
    position: relative;
    width: min(70vmin, 20rem);
    aspect-ratio: 1;
    display: grid;
    place-items: center;
  }

  svg {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
  }

  circle {
    fill: none;
    stroke-width: 4;
    stroke-linecap: round;
  }

  .track {
    stroke: var(--surface-variant);
  }

  .arc {
    stroke: var(--primary);
    transition: stroke-dashoffset 250ms linear;
  }

  .time {
    font-size: clamp(2rem, 9vmin, 3.5rem);
    font-variant-numeric: tabular-nums;
    font-weight: 400;
    color: var(--on-surface);
    line-height: 1;
  }

  @media (prefers-reduced-motion: reduce) {
    .arc {
      transition: none;
    }
  }
</style>

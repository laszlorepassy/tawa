<script lang="ts">
  // A thin line, `fraction` of it filled; read out as progress.
  let { fraction }: { fraction: number } = $props();
  const clamped = $derived(Math.min(1, Math.max(0, fraction)));
</script>

<div class="track" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow={Math.round(clamped * 100)}>
  <div class="fill" style:width="{clamped * 100}%"></div>
</div>

<style>
  .track {
    width: 100%;
    height: 4px;
    overflow: hidden;
    border-radius: 2px;
    background: var(--surface-container-highest);
  }

  .fill {
    height: 100%;
    border-radius: 2px;
    background: var(--primary);
  }
</style>

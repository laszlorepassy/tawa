<script lang="ts">
  // The title of a group of settings or of reminders, large, so that it stands out from the rows.
  let { title }: { title: string } = $props();
</script>

<h2 class="header">{title}</h2>

<style>
  .header {
    margin: 0;
    padding: var(--space-xl) var(--space-lg) var(--space-xs);
    color: var(--primary);
    font-size: var(--type-headline-medium);
    font-weight: 400;
    line-height: 2.25rem;
  }
</style>

<script lang="ts">
  // The question of a reminder that fired while the page is in use: it waits on the page for an answer, as the
  // ReminderQuestionDialog of ReminderQuestion.kt does. One at a time, the oldest first.
  import { pendingReminders } from '../../pwa/reminders.svelte';
  import ReminderDialog from './ReminderDialog.svelte';

  const current = $derived(pendingReminders.list[0]);
</script>

{#if current}
  {#key current.occurrenceId}
    <ReminderDialog notice={current} />
  {/key}
{/if}

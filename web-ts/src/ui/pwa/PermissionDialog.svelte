<script lang="ts">
  import { onMount } from 'svelte';

  // A question for a permission, in the middle over the darkened app. It is left only by one of its two buttons: no
  // cross, no Escape and no click beside it. Enter allows.
  let { message, laterLabel, onLater, allowLabel, onAllow }: {
    message: string;
    /** Left out where there is nothing to put off: an answer that is only to be read. */
    laterLabel?: string;
    onLater?: () => void;
    allowLabel: string;
    onAllow: () => void;
  } = $props();

  let dialog: HTMLDialogElement;
  let allow: HTMLButtonElement;

  onMount(() => {
    dialog.showModal();
    allow.focus();
    return () => dialog.close();
  });

  // A browser that closes it all the same gets it back. The event of our own closing comes after the dialog has left the page.
  const reopen = (event: Event) => {
    const closed = event.currentTarget as HTMLDialogElement | null;
    if (!closed?.isConnected) return;
    closed.showModal();
    allow.focus();
  };

  // A click beside the buttons leaves the focus on none of them, and the key goes to the page's body.
  const onkeydown = (event: KeyboardEvent) => {
    if (event.key !== 'Enter' || event.repeat) return;
    if (event.target !== document.body && event.target !== dialog) return;
    event.preventDefault();
    onAllow();
  };
</script>

<svelte:window {onkeydown} />

<dialog
  bind:this={dialog}
  class="permission"
  aria-labelledby="permission-message"
  closedby="none"
  oncancel={(event) => event.preventDefault()}
  onclose={reopen}
>
  <p id="permission-message" class="message">{message}</p>
  <div class="buttons">
    {#if laterLabel}<button type="button" class="later" onclick={onLater}>{laterLabel}</button>{/if}
    <button type="button" class="allow" bind:this={allow} onclick={onAllow}>{allowLabel}</button>
  </div>
</dialog>

<style>
  .permission {
    /* The notes' stack around it lets the pointer through, and that is inherited even into the top layer. */
    pointer-events: auto;
    box-sizing: border-box;
    width: min(calc(100% - 2 * var(--space-lg)), 26rem);
    padding: var(--space-xl);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .permission::backdrop {
    background: color-mix(in srgb, var(--scrim) 55%, transparent);
  }

  .message {
    margin: 0 0 var(--space-xl);
    font-size: var(--type-body-large);
    line-height: 1.6;
  }

  .buttons {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-sm);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .later {
    padding: 0 var(--space-md);
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    border-radius: 8px;
  }

  .allow {
    background: var(--primary);
    color: var(--on-primary);
  }
</style>

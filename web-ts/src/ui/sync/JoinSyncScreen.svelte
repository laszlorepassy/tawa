<script lang="ts">
  import { onDestroy, onMount, tick } from 'svelte';
  import MenuPage from '../components/MenuPage.svelte';
  import { t, type TextKey } from '../i18n.svelte';
  import { back, openSubView, previousRoute } from '../nav.svelte';
  import type { Route } from '../routes';
  import { joinWithCode } from './sync-service.svelte';
  import { cameraProblemOf, cameraSupported, readPhoto, startCamera } from './qr-camera';
  import { CAMERA_TEXT, JOIN_TEXT } from './sync-texts';

  // Joins a device with the code of another one: its code is read with this device's camera, from a photo, or typed.
  // Back closes the scanner first, as the scanner is a view of this page.
  const SYNC: Route = { name: 'main', screen: 'sync' };

  let scanning = $state(false);
  let video = $state<HTMLVideoElement | undefined>(undefined);
  let typed = $state('');
  let problem = $state<TextKey | null>(null);
  let stopCamera: (() => void) | null = null;
  // Leaves the view the scanner has in the history, if it has one still.
  let leaveView: (() => void) | null = null;

  const stopScanning = (): void => {
    stopCamera?.();
    stopCamera = null;
    scanning = false;
  };

  /** Stops the scanner, and takes its history step back. */
  const closeScanner = (): void => {
    const leave = leaveView;
    leaveView = null;
    stopScanning();
    leave?.();
  };

  const join = async (code: string): Promise<void> => {
    problem = null;
    const result = await joinWithCode(code);
    if (result === 'JOINED') back(previousRoute() ?? SYNC);
    else if (result !== null) problem = JOIN_TEXT[result];
  };

  const scan = async (): Promise<void> => {
    problem = null;
    if (!cameraSupported()) {
      problem = CAMERA_TEXT.unsupported;
      return;
    }
    scanning = true;
    await tick();
    if (!video) {
      scanning = false;
      return;
    }
    leaveView = openSubView(() => {
      leaveView = null;
      stopScanning();
    });
    try {
      stopCamera = await startCamera(video, (text) => {
        closeScanner();
        void join(text);
      });
    } catch (failure) {
      problem = CAMERA_TEXT[cameraProblemOf((failure as { name?: string } | null)?.name ?? '')];
      closeScanner();
    }
  };

  const onPhoto = async (event: Event): Promise<void> => {
    const input = event.currentTarget as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    problem = null;
    try {
      const code = await readPhoto(file);
      if (code === null) problem = 'web_sync_photo_none';
      else await join(code);
    } catch (failure) {
      console.error(failure);
      problem = 'web_sync_photo_failed';
    }
  };

  const submit = (event: SubmitEvent): void => {
    event.preventDefault();
    const code = typed.trim();
    if (code) void join(code);
  };

  // A hidden page does not keep the camera on.
  const hide = (): void => {
    if (document.visibilityState === 'hidden' && scanning) closeScanner();
  };
  onMount(() => {
    document.addEventListener('visibilitychange', hide);
    return () => document.removeEventListener('visibilitychange', hide);
  });
  onDestroy(() => {
    leaveView = null;
    stopScanning();
  });
</script>

<MenuPage title={t('sync_title')} onBack={() => back(previousRoute() ?? SYNC)}>
  <div class="join">
    <p class="body">{t('web_sync_join_text')}</p>

    {#if scanning}
      <div class="scanner">
        <video bind:this={video} class="view" playsinline muted aria-label={t('web_sync_scanning')}></video>
        <p class="body">{t('web_sync_scanning')}</p>
        <button type="button" class="outlined" onclick={closeScanner}>{t('web_sync_stop_camera')}</button>
      </div>
    {:else}
      <button type="button" class="primary" onclick={() => void scan()}>{t('web_sync_scan_now')}</button>
      <label class="outlined photo">
        <span>{t('web_sync_photo')}</span>
        <input type="file" accept="image/*" onchange={onPhoto} />
      </label>

      <form class="typed" onsubmit={submit}>
        <label class="field">
          <span class="label">{t('sync_code_label')}</span>
          <input type="text" bind:value={typed} autocomplete="off" autocapitalize="off" spellcheck="false" />
        </label>
        <button type="submit" class="outlined" disabled={typed.trim() === ''}>{t('sync_enter_code')}</button>
      </form>
    {/if}

    {#if problem}<p class="problem" role="alert">{t(problem)}</p>{/if}
    <p class="hint">{t('web_sync_join_scan_hint')}</p>
  </div>
</MenuPage>

<style>
  .join {
    display: flex;
    flex-direction: column;
    gap: var(--space-lg);
    padding: var(--space-lg);
  }

  .body,
  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .hint {
    font-size: var(--type-body-small);
  }

  .problem {
    margin: 0;
    color: var(--error);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .scanner {
    display: flex;
    flex-direction: column;
    gap: var(--space-md);
    align-items: center;
  }

  .view {
    width: 100%;
    max-width: 480px;
    aspect-ratio: 4 / 3;
    border-radius: 16px;
    background: #000;
    object-fit: cover;
  }

  button,
  .photo {
    box-sizing: border-box;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 8px;
    font: inherit;
    cursor: pointer;
  }

  .primary {
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }

  .outlined,
  .photo {
    color: var(--primary);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .photo {
    position: relative;
  }

  .photo input {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    opacity: 0;
    cursor: pointer;
  }

  button:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  .typed {
    display: flex;
    flex-direction: column;
    gap: var(--space-sm);
    margin: 0;
  }

  .field {
    display: flex;
    flex-direction: column;
    gap: var(--space-xs);
  }

  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-body-small);
  }

  .typed input {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
    font-family: var(--font-mono, monospace);
  }
</style>

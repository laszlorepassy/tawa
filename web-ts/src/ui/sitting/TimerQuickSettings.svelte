<script lang="ts">
  import Icon from '../Icon.svelte';
  import { t } from '../i18n.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';
  import { MAX_WORDING_LENGTH, ownWording, setOwnWording } from '../settings/settings-store';
  import { SOUND_LABEL, intervalLabel } from './signal-texts';
  import { playSound, stopSound } from './sitting-sound';
  import { clampVolume, readGeneralSetup, readOwnSetups, readVolume, rememberChoices, rememberVolume, setupFor } from './sitting-settings';
  import { INTERVALS, SOUNDS, type GongSound, type IntervalGong, type SetupChoices, type SittingText, type SoundChoice } from './sitting-types';

  // All that can be set for the sittings of one practice, an icon each (TimerQuickSettings.kt). What is chosen counts at
  // once, for this practice only; the wordings are the same for every practice.
  let { setupKey }: { setupKey: string } = $props();

  const read = () => setupFor(setupKey, readGeneralSetup(), readOwnSetups());
  // Read again when a choice is made, and when the page shows another practice.
  let changes = $state(0);
  const setup = $derived.by(() => (changes, read()));
  let open = $state<'signal' | 'texts' | null>(null);
  // The loudness of every bowl and gong: read when the signal dialog opens, kept as the slider moves.
  let volume = $state(readVolume());
  const openSignal = () => {
    volume = readVolume();
    open = 'signal';
  };
  // Moving the slider only shows the loudness; its release keeps it and plays a sound as a test.
  const volumeMoved = (event: Event & { currentTarget: HTMLInputElement }) => {
    volume = clampVolume(Number(event.currentTarget.value));
  };
  const volumeReleased = (event: Event & { currentTarget: HTMLInputElement }) => {
    volume = clampVolume(Number(event.currentTarget.value));
    rememberVolume(volume);
    playSound(setup.startSound !== 'NONE' ? setup.startSound : setup.intervalSound);
  };

  const change = (choices: SetupChoices) => {
    rememberChoices(setupKey, choices);
    changes += 1;
  };
  const sound = (field: 'startSound' | 'endSound' | 'intervalSound', value: SoundChoice) => {
    change({ [field]: value });
    if (value === 'NONE') stopSound();
    else playSound(value);
  };
  const close = () => {
    stopSound();
    open = null;
  };

  const TEXTS: SittingText[] = ['OPENING', 'DEDICATION'];
  const shows = (text: SittingText): boolean => (text === 'OPENING' ? setup.opening : setup.dedication);
  const titleOf = (text: SittingText): string => t(text === 'OPENING' ? 'settings_opening' : 'settings_dedication');
  const traditional = (text: SittingText): string => t(text === 'OPENING' ? 'sitting_opening_default' : 'sitting_dedication_default');
  const wordingOf = (text: SittingText): string => (changes, ownWording(text) ?? traditional(text));
  const keep = (text: SittingText, typed: string) => {
    setOwnWording(text, typed.slice(0, MAX_WORDING_LENGTH), traditional(text));
    changes += 1;
  };

  const silent = $derived(setup.startSound === 'NONE' && setup.endSound === 'NONE' && setup.intervalGong === 'OFF');
  const signalLabel = $derived(
    silent
      ? `${t('sitting_settings_signal')}: ${t('settings_off')}`
      : t('sitting_settings_signal') +
          (setup.intervalGong === 'OFF' ? '' : `, ${t('settings_sitting_interval')}: ${intervalLabel(setup.intervalGong)}`),
  );
  const shownTexts = $derived(TEXTS.filter(shows).map(titleOf));
  const textsLabel = $derived(`${t('timer_quick_texts')}: ${shownTexts.join(', ') || t('settings_off')}`);
</script>

<div class="icons">
  <button type="button" class="icon" class:off={silent} onclick={openSignal}>
    <span class="glyph"><Icon name="Bell" /></span>
    <span>{signalLabel}</span>
  </button>
  <button type="button" class="icon" class:off={shownTexts.length === 0} onclick={() => (open = 'texts')}>
    <span class="glyph"><Icon name="Book" /></span>
    <span>{textsLabel}</span>
  </button>
</div>

{#if open === 'signal'}
  <TodayDialog title={t('sitting_settings_signal')} cancelLabel="timer_length_done" onDone={close}>
    {#each [['startSound', 'settings_sitting_sound_start'], ['endSound', 'settings_sitting_sound_end']] as const as [field, title] (field)}
      <label class="field">
        <span>{t(title)}</span>
        <select value={setup[field]} onchange={(event) => sound(field, event.currentTarget.value as SoundChoice)}>
          <option value="NONE">{t('gong_sound_none')}</option>
          {#each SOUNDS as item (item)}<option value={item}>{t(SOUND_LABEL[item])}</option>{/each}
        </select>
      </label>
    {/each}
    <label class="field">
      <span>{t('settings_sitting_interval')}</span>
      <select value={setup.intervalGong} onchange={(event) => change({ intervalGong: event.currentTarget.value as IntervalGong })}>
        {#each INTERVALS as item (item)}<option value={item}>{intervalLabel(item)}</option>{/each}
      </select>
    </label>
    {#if setup.intervalGong !== 'OFF'}
      <label class="field">
        <span>{t('settings_sitting_interval_sound')}</span>
        <select value={setup.intervalSound} onchange={(event) => sound('intervalSound', event.currentTarget.value as GongSound)}>
          {#each SOUNDS as item (item)}<option value={item}>{t(SOUND_LABEL[item])}</option>{/each}
        </select>
      </label>
    {/if}
    <label class="field">
      <span>{t('settings_sitting_volume')}</span>
      <span class="volume">
        <input type="range" min="0" max="100" step="5" value={volume} oninput={volumeMoved} onchange={volumeReleased} />
        <output>{volume} %</output>
      </span>
    </label>
  </TodayDialog>
{:else if open === 'texts'}
  <TodayDialog title={t('timer_quick_texts')} cancelLabel="timer_length_done" onDone={close}>
    {#if shownTexts.length > 0}<p class="note">{t('sitting_settings_common_wording')}</p>{/if}
    {#each TEXTS as text (text)}
      <label class="toggle">
        <span>{titleOf(text)}</span>
        <input
          type="checkbox"
          checked={shows(text)}
          onchange={(event) => change(text === 'OPENING' ? { opening: event.currentTarget.checked } : { dedication: event.currentTarget.checked })}
        />
      </label>
      {#if shows(text)}
        <textarea rows="3" maxlength={MAX_WORDING_LENGTH} aria-label={titleOf(text)} value={wordingOf(text)} onchange={(event) => keep(text, event.currentTarget.value)}></textarea>
        {#if wordingOf(text) !== traditional(text)}
          <button type="button" class="restore" onclick={() => keep(text, '')}>{t('settings_text_restore')}</button>
        {/if}
      {/if}
    {/each}
  </TodayDialog>
{/if}

<style>
  .icons {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-sm);
  }

  /* No frame: a quiet ground, the corners of the other buttons, and the name beside the sign. */
  .icon {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
  }

  .glyph {
    position: relative;
    display: grid;
    place-items: center;
  }

  /* Off: struck through. */
  .icon.off {
    color: var(--on-surface-variant);
  }

  .icon.off .glyph::after {
    content: '';
    position: absolute;
    width: 120%;
    height: 2px;
    background: currentColor;
    rotate: 45deg;
  }

  .field {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  select,
  textarea {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  textarea {
    resize: vertical;
  }

  .volume {
    display: flex;
    align-items: center;
    gap: var(--space-md);
    min-height: var(--dimen-min-touch-target);
    color: var(--on-surface);
  }

  .volume input {
    flex: 1;
    accent-color: var(--primary);
  }

  .volume output {
    min-width: 3.5em;
    text-align: end;
    font-size: var(--type-body-medium);
  }

  .note {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .toggle {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-md);
    min-height: var(--dimen-min-touch-target);
  }

  .restore {
    justify-self: start;
    min-height: var(--dimen-min-touch-target);
    padding: 0;
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
    border-radius: 8px;
  }
</style>

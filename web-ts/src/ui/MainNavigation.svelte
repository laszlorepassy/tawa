<script lang="ts">
  import type { Snippet } from 'svelte';
  import Icon from './Icon.svelte';
  import { t } from './i18n.svelte';
  import type { IconName } from './iconName';
  import { SCREEN_ICONS } from './screens';
  import { MAIN_SCREENS, SCREEN_LABELS, isUnderMore, type MainScreen } from './routes';

  // The navigation, always in sight: a bar under the content, or a rail beside it from 600px. `selected` is `null` on
  // the page "More". `swipes` is whether a sideways swipe turns to the next screen of the bar.
  let { selected, onSelect, onMore, swipes = true, children }: {
    selected: MainScreen | null;
    onSelect: (screen: MainScreen) => void;
    onMore: () => void;
    swipes?: boolean;
    children: Snippet;
  } = $props();

  const WIDE_WIDTH = 600;
  const SWIPE_DISTANCE = 96;
  const pages = MAIN_SCREENS.filter((screen) => !isUnderMore(screen));
  const swipePage = $derived(selected !== null && swipes && pages.includes(selected) ? selected : null);

  let startX = 0;
  let startY = 0;

  function swipeStart(event: PointerEvent) {
    startX = event.clientX;
    startY = event.clientY;
  }

  // A sideways drag on a narrow window; a tap, or a drag the content has used, is not one.
  function swipeEnd(event: PointerEvent) {
    if (swipePage === null || window.innerWidth >= WIDE_WIDTH) return;
    if ((event.target as Element).closest('button, a, input, select, textarea, label')) return;
    const dx = event.clientX - startX;
    const dy = event.clientY - startY;
    if (Math.abs(dx) < SWIPE_DISTANCE || Math.abs(dx) <= Math.abs(dy)) return;
    const next = pages[pages.indexOf(swipePage) + (dx < 0 ? 1 : -1)];
    if (next) onSelect(next);
  }
</script>

<div class="shell">
  <div class="content" role="presentation" onpointerdown={swipeStart} onpointerup={swipeEnd}>
    {@render children()}
  </div>
  <nav>
    {#each pages as screen (screen)}
      {@render entry(SCREEN_ICONS[screen], t(SCREEN_LABELS[screen]), selected === screen, () => onSelect(screen))}
    {/each}
    {@render entry('More', t('menu_more'), selected === null || isUnderMore(selected), onMore)}
  </nav>
</div>

{#snippet entry(icon: IconName, label: string, isSelected: boolean, action: () => void)}
  <button type="button" class={["entry", isSelected && "selected"]} aria-current={isSelected ? 'page' : undefined} onclick={action}>
    <span class="pill"><Icon name={icon} /></span>
    <span class="label">{label}</span>
  </button>
{/snippet}

<style>
  .shell {
    display: flex;
    flex-direction: column;
    min-height: 100dvh;
    background: var(--background);
  }

  .content {
    flex: 1;
    min-width: 0;
    /* Sideways drags are left to the page, to turn to the next screen; what scrolls sideways itself still does. */
    touch-action: pan-y pinch-zoom;
  }

  /* For what is to stay above the bar. */
  .shell {
    --navigation-height: calc(5rem + env(safe-area-inset-bottom));
  }

  nav {
    position: sticky;
    bottom: 0;
    z-index: 1;
    display: flex;
    padding-bottom: env(safe-area-inset-bottom);
    background: var(--surface-container);
  }

  .entry {
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    align-items: center;
    gap: var(--space-xxs, 2px);
    min-width: 0;
    margin: var(--space-sm) 2px;
    padding: var(--space-xs) 1px;
    border: 0;
    border-radius: 8px;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    cursor: pointer;
  }

  .pill {
    display: grid;
    place-items: center;
    width: min(4rem, 100%);
    height: 1.75rem;
  }

  .entry.selected {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }

  /* The names stop growing at the standard size, so that they are not cut off by the bar. */
  .label {
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: min(var(--type-label-medium), 12px);
    font-weight: 500;
  }

  @media (min-width: 600px) {
    .shell {
      --navigation-height: 0px;
      flex-direction: row;
    }

    nav {
      order: -1;
      top: 0;
      flex-direction: column;
      align-items: stretch;
      width: 6.5rem;
      height: 100dvh;
      box-sizing: border-box;
      padding: var(--space-md) var(--space-xs);
      gap: var(--space-xs);
    }

    .entry {
      flex: none;
      margin: 0;
      padding: var(--space-sm) var(--space-xs);
    }
  }
</style>

<script lang="ts">
  // The thin stroke glyphs of TawaIcons.kt: 24x24 viewport, currentColor, round caps and joins.
  // Each icon is its path data and its stroke width.

  const REGULAR = 1.6;
  const MEDIUM = 1.8;
  const HEAVY = 2;
  const BEAD = 3.2;

  const ICONS = {
    List: [REGULAR, 'M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01'],
    More: [BEAD, 'M5 12h.01M12 12h.01M19 12h.01'],
    Gear: [
      REGULAR,
      'M6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M9.8 12a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0' +
        'M12 6V3.5M12 18v2.5M6 12H3.5M18 12h2.5' +
        'M16.24 7.76l1.77 -1.77M7.76 7.76l-1.77 -1.77M16.24 16.24l1.77 1.77M7.76 16.24l-1.77 1.77',
    ],
    Clock: [REGULAR, 'M4 12a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M12 7.5V12l3 2'],
    Beads: [
      BEAD,
      'M12 4h.01M16.7 5.5h.01M19.6 9.5h.01M19.6 14.5h.01M16.7 18.5h.01' +
        'M12 20h.01M7.3 18.5h.01M4.4 14.5h.01M4.4 9.5h.01M7.3 5.5h.01',
    ],
    Bars: [REGULAR, 'M4 20h16M7 16.5v-5M12 16.5v-11M17 16.5v-8'],
    Export: [REGULAR, 'M12 15V4M8 8l4-4 4 4M5 14v5.5h14V14'],
    Sync: [
      REGULAR,
      'M4.5 11a7.7 7.7 0 0 1 14-3.5M19 3.5v4.5h-4.5M19.5 13a7.7 7.7 0 0 1-14 3.5M5 20.5V16h4.5',
    ],
    Cookie: [
      REGULAR,
      'M12 3a9 9 0 1 0 9 9a3.5 3.5 0 0 1-4.5-4.5a3.5 3.5 0 0 1-4.5-4.5z' +
        'M8.5 10.5h.01M9 15.5h.01M14 16h.01M13 11.5h.01',
    ],
    Info: [REGULAR, 'M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 11v5.5M12 7.5h.01'],
    Help: [
      REGULAR,
      // Without a circle of its own: the button around it is the circle.
      'M8 8.5a4 4 0 1 1 5.8 3.6c-1.1.55-1.8 1.4-1.8 2.9M12 19h.01',
    ],
    Add: [HEAVY, 'M12 5v14M5 12h14'],
    Play: [MEDIUM, 'M8 6l10 6-10 6z'],
    Check: [HEAVY, 'M5 12.5l4.5 4.5L19 7.5'],
    Close: [MEDIUM, 'M7 7l10 10M17 7L7 17'],
    Save: [REGULAR, 'M5 5h11l3 3v11H5zM8.5 5v4h6V5M8.5 19v-5.5h7V19'],
    Bin: [REGULAR, 'M5 7h14M9.5 7V4.5h5V7M7 7l.8 12.5h8.4L17 7M10.5 10.5v5.5M13.5 10.5v5.5'],
    Pencil: [REGULAR, 'M5 19l1-4L16 5l3 3L9 18zM14 7l3 3'],
    Bell: [REGULAR, 'M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15l1.5 -1.5zM10 20.5h4'],
    Sound: [REGULAR, 'M4.5 10v4h3l4 3.5v-11l-4 3.5zM15 9.5a3.5 3.5 0 0 1 0 5M17.5 7a7 7 0 0 1 0 10'],
    Gong: [REGULAR, 'M4.5 4h15M8 4v4.5M16 4v4.5M6 14a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M12 14h.01'],
    Book: [
      REGULAR,
      'M12 7c-2 -1.5 -5 -2 -8 -2v13c3 0 6 .5 8 2c2 -1.5 5 -2 8 -2v-13c-3 0 -6 .5 -8 2zM12 7v13',
    ],
    Heart: [REGULAR, 'M12 20c-5 -4 -8 -7 -8 -10.5a4.2 4.2 0 0 1 8 -1.5a4.2 4.2 0 0 1 8 1.5c0 3.5 -3 6.5 -8 10.5z'],
    Moon: [REGULAR, 'M19.5 14.5a8 8 0 1 1 -10 -10a6.5 6.5 0 0 0 10 10z'],
    Pause: [HEAVY, 'M9 6v12M15 6v12'],
    ChevronDown: [REGULAR, 'M6 9l6 6 6-6'],
    ChevronUp: [REGULAR, 'M6 15l6-6 6 6'],
    // Auto-mirrored in right-to-left text, see the rule below.
    ChevronStart: [REGULAR, 'M15 6l-6 6 6 6'],
    ChevronEnd: [REGULAR, 'M9 6l6 6-6 6'],
    Search: [REGULAR, 'M10.5 4.5a6 6 0 1 0 0 12a6 6 0 1 0 0-12M15 15l4.5 4.5'],
  } satisfies Record<string, [number, string]>;

  type IconName = keyof typeof ICONS;

  let { name, size = '1.5rem' }: { name: IconName; size?: string } = $props();

  const icon = $derived(ICONS[name]);
  const mirrored = $derived(name === 'ChevronStart' || name === 'ChevronEnd');
</script>

<svg
  class={["icon", { mirrored }]}
  width={size}
  height={size}
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width={icon[0]}
  stroke-linecap="round"
  stroke-linejoin="round"
  aria-hidden="true"
  focusable="false"
>
  <path d={icon[1]} />
</svg>

<style>
  .icon {
    display: inline-block;
    flex: none;
    vertical-align: middle;
  }

  :global(:dir(rtl)) .icon.mirrored {
    transform: scaleX(-1);
  }
</style>

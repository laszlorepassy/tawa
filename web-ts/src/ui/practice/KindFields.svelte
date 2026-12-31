<script lang="ts">
  import { MAX_MANTRA_GOAL, PRACTICE_TYPES, type PracticeType } from '../../domain/model';
  import { t, type TextKey } from '../i18n.svelte';
  import {
    DAILY_GOAL_RANGE,
    MAX_EARLIER_MALAS,
    WEEKLY_GOAL_RANGE,
    clampInt,
    dailyGoalOf,
    weeklyGoalStart,
    type EditorForm,
  } from './editor-form';

  // What a "Yes" means for the practice (its type), how much of it makes a day or a week complete, and for a counted
  // practice the malas from before the app and the goal of all its mantras. The form is changed through `onChange`.
  let { form, onChange }: { form: EditorForm; onChange: (patch: Partial<EditorForm>) => void } = $props();

  const TYPE_LABEL: Record<PracticeType, TextKey> = {
    TIMED: 'practice_type_timed',
    COUNT: 'practice_type_count',
    UNTIMED: 'practice_type_untimed',
  };
  const TYPE_HINT: Record<PracticeType, TextKey> = {
    TIMED: 'practice_type_timed_hint',
    COUNT: 'practice_type_count_hint',
    UNTIMED: 'practice_type_untimed_hint',
  };
  const GOAL_LABEL: Record<PracticeType, TextKey> = {
    TIMED: 'practice_editor_goal_sittings',
    COUNT: 'practice_editor_goal_malas',
    UNTIMED: 'practice_editor_goal_times',
  };

  const group = $props.id();
  const weekly = $derived(form.weeklyGoal !== null);

  function setScope(perWeek: boolean) {
    onChange({ weeklyGoal: perWeek ? weeklyGoalStart(form) : null });
  }

</script>

<div class="kind">
  <label class="field">
    <span class="label">{t('practice_editor_practice_label')}</span>
    <select
      value={form.practiceType}
      onchange={(event) => onChange({ practiceType: event.currentTarget.value as PracticeType })}
    >
      {#each PRACTICE_TYPES as type (type)}
        <option value={type}>{t(TYPE_LABEL[type])}</option>
      {/each}
    </select>
  </label>
  <p class="hint">{t(TYPE_HINT[form.practiceType])}</p>

  <div class="scope" role="radiogroup" aria-label={t('practice_editor_per_day')}>
    <label class="choice">
      <input type="radio" name={`${group}-scope`} checked={!weekly} onchange={() => setScope(false)} />
      <span>{t('practice_editor_per_day')}</span>
    </label>
    <label class="choice">
      <input type="radio" name={`${group}-scope`} checked={weekly} onchange={() => setScope(true)} />
      <span>{t('practice_editor_per_week')}</span>
    </label>
  </div>

  {#if !weekly}
    <label class="field">
      <span class="label">{t(GOAL_LABEL[form.practiceType])}</span>
      <input
        type="number"
        inputmode="numeric"
        min={DAILY_GOAL_RANGE.lowest}
        max={DAILY_GOAL_RANGE.highest}
        value={dailyGoalOf(form)}
        onchange={(event) => {
          const goal = clampInt(event.currentTarget.valueAsNumber, DAILY_GOAL_RANGE.lowest, DAILY_GOAL_RANGE.highest);
          event.currentTarget.value = String(goal);
          onChange({ chosenGoal: goal });
        }}
      />
    </label>
  {:else}
    <label class="field">
      <span class="label">{t('practice_editor_goal_days')}</span>
      <input
        type="number"
        inputmode="numeric"
        min={WEEKLY_GOAL_RANGE.lowest}
        max={WEEKLY_GOAL_RANGE.highest}
        value={form.weeklyGoal}
        onchange={(event) => {
          const days = clampInt(event.currentTarget.valueAsNumber, WEEKLY_GOAL_RANGE.lowest, WEEKLY_GOAL_RANGE.highest);
          event.currentTarget.value = String(days);
          onChange({ weeklyGoal: days });
        }}
      />
    </label>
  {/if}

  {#if form.practiceType === 'COUNT'}
    <label class="field">
      <span class="label">{t('practice_editor_earlier_malas')}</span>
      <input
        type="number"
        inputmode="numeric"
        min="0"
        max={MAX_EARLIER_MALAS}
        placeholder="0"
        aria-describedby={`${group}-earlier`}
        value={form.earlierMalas === 0 ? '' : form.earlierMalas}
        onchange={(event) => {
          const malas = clampInt(event.currentTarget.valueAsNumber, 0, MAX_EARLIER_MALAS);
          event.currentTarget.value = malas === 0 ? '' : String(malas);
          onChange({ earlierMalas: malas });
        }}
      />
      <span id={`${group}-earlier`} class="hint">{t('practice_editor_earlier_malas_hint')}</span>
    </label>

    <label class="field">
      <span class="label">{t('practice_editor_total_goal')}</span>
      <input
        type="number"
        inputmode="numeric"
        min="0"
        max={MAX_MANTRA_GOAL}
        placeholder="0"
        aria-describedby={`${group}-total`}
        value={form.mantraGoal ?? ''}
        onchange={(event) => {
          const mantras = clampInt(event.currentTarget.valueAsNumber, 0, MAX_MANTRA_GOAL);
          event.currentTarget.value = mantras === 0 ? '' : String(mantras);
          onChange({ mantraGoal: mantras > 0 ? mantras : null });
        }}
      />
      <span id={`${group}-total`} class="hint">{t('practice_editor_mantra_goal_hint')}</span>
    </label>
  {/if}
</div>

<style>
  .kind {
    display: grid;
    gap: var(--space-md);
    margin-top: var(--space-xl);
  }

  .field {
    display: grid;
    gap: var(--space-xs);
  }

  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-label-large);
  }

  select,
  input[type='number'] {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface-container-highest);
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .scope {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-lg);
  }

  .choice {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    min-height: var(--dimen-min-touch-target);
    font-size: var(--type-body-large);
    cursor: pointer;
  }

  .choice input {
    width: 1.25rem;
    height: 1.25rem;
    margin: 0;
    accent-color: var(--primary);
  }
</style>

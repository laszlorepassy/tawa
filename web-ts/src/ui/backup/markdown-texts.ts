// The words and dates of the Markdown export, in the language the page is shown in (MarkdownTextsFactory.kt).
import type { MarkdownTexts } from '../../domain/markdown';
import type { LocalDate } from '../../domain/model';
import { language, plural, t } from '../i18n.svelte';

const formatDate = (date: LocalDate, options: Intl.DateTimeFormatOptions): string =>
  new Intl.DateTimeFormat(language(), options).format(new Date(`${date}T12:00:00`));

export const markdownTexts = (): MarkdownTexts => ({
  nothingRecorded: t('markdown_nothing_recorded'),
  dayColumn: t('markdown_day'),
  totalLabel: t('markdown_total'),
  sittingsHeading: t('markdown_sittings_heading'),
  malasHeading: t('markdown_malas_heading'),
  untimedHeading: t('markdown_untimed_heading'),
  title: (from, to) =>
    t(
      'markdown_title',
      [...new Set([from, to])]
        .map((date) => formatDate(date, { year: 'numeric', month: 'long', day: 'numeric' }))
        .join(' \u2013 '),
    ),
  day: (date, withYear) =>
    formatDate(date, withYear ? { year: 'numeric', month: 'short', day: 'numeric' } : { month: 'short', day: 'numeric' }),
  sittings: (count) => plural('markdown_sittings', count, count),
  minutes: (count) => t('minutes_value', count),
  malas: (count) => plural('markdown_malas', count, count),
  times: (count) => plural('markdown_times', count, count),
  practisedOn: (days, of) => t('markdown_practised', days, of),
});

package hu.repassylaszlo.tawa.core.ui

import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.Texts
import hu.repassylaszlo.tawa.core.ui.text.datePattern
import hu.repassylaszlo.tawa.domain.MarkdownTexts
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/** Makes the [MarkdownTexts] of each document anew, since the language can change while the app runs. */
class MarkdownTextsFactory @Inject constructor(private val texts: TextSource) {
    fun create(): MarkdownTexts = LocalizedMarkdownTexts(texts.current())
}

private class LocalizedMarkdownTexts(private val texts: Texts) : MarkdownTexts {
    override val nothingRecorded = texts.get(Str.markdown_nothing_recorded)
    override val dayColumn = texts.get(Str.markdown_day)
    override val totalLabel = texts.get(Str.markdown_total)
    override val sittingsHeading = texts.get(Str.markdown_sittings_heading)
    override val malasHeading = texts.get(Str.markdown_malas_heading)
    override val untimedHeading = texts.get(Str.markdown_untimed_heading)

    override fun title(from: LocalDate, to: LocalDate): String {
        val days = listOf(from, to).distinct().joinToString(" – ") { format(it, Str.date_pattern_long) }
        return texts.get(Str.markdown_title, days)
    }

    override fun day(date: LocalDate, withYear: Boolean): String =
        format(date, if (withYear) Str.date_pattern_day_with_year else Str.date_pattern_day)

    override fun sittings(count: Int): String =
        texts.plural(Plural.markdown_sittings, count, count)

    override fun minutes(count: Int): String = texts.get(Str.minutes_value, count)

    override fun malas(count: Int): String =
        texts.plural(Plural.markdown_malas, count, count)

    override fun times(count: Int): String =
        texts.plural(Plural.markdown_times, count, count)

    override fun practisedOn(days: Int, of: Int): String = texts.get(Str.markdown_practised, days, of)

    private fun format(date: LocalDate, pattern: Str): String =
        datePattern(texts.get(pattern), texts.locale).format(date)
}

package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.MarkdownTexts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Makes the [MarkdownTexts] of each document anew, since the language can change while the app runs. */
class MarkdownTextsFactory @Inject constructor(@param:ApplicationContext private val context: Context) {
    fun create(): MarkdownTexts = ResourceMarkdownTexts(context.localized())
}

private class ResourceMarkdownTexts(private val context: Context) : MarkdownTexts {
    override val nothingRecorded = context.getString(R.string.markdown_nothing_recorded)
    override val dayColumn = context.getString(R.string.markdown_day)
    override val totalLabel = context.getString(R.string.markdown_total)
    override val sittingsHeading = context.getString(R.string.markdown_sittings_heading)
    override val malasHeading = context.getString(R.string.markdown_malas_heading)

    override fun title(from: LocalDate, to: LocalDate): String {
        val days = listOf(from, to).distinct().joinToString(" – ") { format(it, R.string.date_pattern_long) }
        return context.getString(R.string.markdown_title, days)
    }

    override fun day(date: LocalDate, withYear: Boolean): String =
        format(date, if (withYear) R.string.date_pattern_day_with_year else R.string.date_pattern_day)

    override fun sittings(count: Int): String =
        context.resources.getQuantityString(R.plurals.markdown_sittings, count, count)

    override fun minutes(count: Int): String = context.getString(R.string.minutes_value, count)

    override fun malas(count: Int): String =
        context.resources.getQuantityString(R.plurals.markdown_malas, count, count)

    override fun practisedOn(days: Int, of: Int): String = context.getString(R.string.markdown_practised, days, of)

    private fun format(date: LocalDate, pattern: Int): String =
        DateTimeFormatter.ofPattern(context.getString(pattern), context.appLocale).format(date)
}

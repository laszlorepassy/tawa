package hu.repassylaszlo.tawa.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The app's own texts are resources, which this module cannot read; the wording is not under test here. */
internal object EnglishMarkdownTexts : MarkdownTexts {
    override val nothingRecorded = "Nothing recorded."
    override val dayColumn = "Day"
    override val totalLabel = "Total"
    override val sittingsHeading = "Timed sittings"
    override val malasHeading = "Malas"

    override fun title(from: LocalDate, to: LocalDate) = "Practice, $from to $to"

    override fun day(date: LocalDate, withYear: Boolean): String =
        DateTimeFormatter.ofPattern(if (withYear) "EEE d MMM yyyy" else "EEE d MMM", Locale.ENGLISH).format(date)

    override fun sittings(count: Int) = if (count == 1) "1 sitting" else "$count sittings"

    override fun minutes(count: Int) = "$count min"

    override fun malas(count: Int) = if (count == 1) "1 mala" else "$count malas"

    override fun practisedOn(days: Int, of: Int) = "practised on $days of $of days"
}

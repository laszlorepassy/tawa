package hu.repassylaszlo.tawa.domain

import kotlinx.datetime.LocalDate

/**
 * Every word and date of [RangeMarkdown]. This module has no resources, so the app passes them in, in the
 * language it is shown in.
 */
interface MarkdownTexts {
    val nothingRecorded: String
    val dayColumn: String
    val totalLabel: String
    val sittingsHeading: String
    val malasHeading: String
    val untimedHeading: String

    /** The heading of the days [from]..[to], both included. */
    fun title(from: LocalDate, to: LocalDate): String

    /** One day as a row's label; [withYear] when the table spans more than one. */
    fun day(date: LocalDate, withYear: Boolean = false): String

    fun sittings(count: Int): String

    /** The length of sittings, as short as a table cell needs it. */
    fun minutes(count: Int): String

    fun malas(count: Int): String

    /** How many times something was done. */
    fun times(count: Int): String

    fun practisedOn(days: Int, of: Int): String
}

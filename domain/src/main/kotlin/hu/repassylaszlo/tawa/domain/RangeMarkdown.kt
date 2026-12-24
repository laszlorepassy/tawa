package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One practice of an export; [entries] are those of the exported days. */
data class RangePractice(val name: String, val type: PracticeType, val entries: List<Entry>)

/**
 * A free range of days as Markdown: one table for the timed sittings, one for the malas and one for what was only
 * done or not, with the days as rows and the practices as columns.
 */
object RangeMarkdown {
    fun format(from: LocalDate, to: LocalDate, practices: List<RangePractice>, texts: MarkdownTexts): String {
        val done = practices
            .map { practice ->
                practice.copy(entries = practice.entries.mapNotNull { shown(practice.type, it) })
            }
            .filter { it.entries.isNotEmpty() }
        val sections = PracticeType.entries.mapNotNull { type ->
            done.filter { it.type == type }.takeIf { it.isNotEmpty() }?.let { section(type, it, from, to, texts) }
        }
        val body = sections.ifEmpty { listOf(texts.nothingRecorded) }
        return (listOf("## ${texts.title(from, to)}") + body).joinToString("\n\n", postfix = "\n")
    }

    /** A practice can become an untimed one later: then the length of its former sittings is no longer told. */
    private fun shown(type: PracticeType, entry: Entry): Entry? = when {
        entry.status == EntryStatus.COMPLETED -> if (type == PracticeType.UNTIMED) entry.copy(minutes = null) else entry
        entry.interrupted && type != PracticeType.UNTIMED -> entry
        else -> null
    }

    private fun section(
        type: PracticeType,
        practices: List<RangePractice>,
        from: LocalDate,
        to: LocalDate,
        texts: MarkdownTexts,
    ): String {
        val days = practices.flatMap { practice -> practice.entries.map { it.date } }.distinct().sorted()
        val severalPractices = practices.size > 1
        fun row(label: String, entriesOf: (RangePractice) -> List<Entry>): List<String> {
            val entries = practices.map(entriesOf)
            val total = listOf(entries.flatten()).filter { severalPractices }
            return listOf(label) + entries.map { cell(type, it, texts) } +
                total.map { "${amount(type, it)}${minutes(it, texts)}" }
        }

        val header = listOf(texts.dayColumn) + practices.map { it.name } +
            listOf(texts.totalLabel).filter { severalPractices }
        val rows = days.map { day ->
            row(texts.day(day, withYear = from.year != to.year)) { it.entries.filter { entry -> entry.date == day } }
        }
        val total = row(texts.totalLabel) { it.entries }.map { "**$it**" }

        val all = practices.flatMap { it.entries }
        val amount = amount(type, all)
        val (heading, amountText) = when (type) {
            PracticeType.TIMED -> texts.sittingsHeading to texts.sittings(amount)
            PracticeType.COUNT -> texts.malasHeading to texts.malas(amount)
            PracticeType.UNTIMED -> texts.untimedHeading to texts.times(amount)
        }
        val length = ChronoUnit.DAYS.between(from, to).toInt() + 1
        return "### $heading\n\n${markdownTable(header, rows + listOf(total))}\n\n" +
            "**${texts.totalLabel}:** $amountText${minutes(all, texts)}$MARKDOWN_SEPARATOR" +
                texts.practisedOn(days.size, length)
    }

    private fun amount(type: PracticeType, entries: List<Entry>): Int = when (type) {
        PracticeType.TIMED, PracticeType.UNTIMED -> entries.count { !it.interrupted }
        PracticeType.COUNT -> entries.sumOf { it.value ?: 0 }
    }

    private fun minutes(entries: List<Entry>, texts: MarkdownTexts): String {
        val known = entries.mapNotNull { it.minutes }
        return if (known.isEmpty()) "" else " (${texts.minutes(known.sum())})"
    }

    /** A mantra answered without a number still shows that it was done. */
    private fun cell(type: PracticeType, entries: List<Entry>, texts: MarkdownTexts): String {
        val amount = amount(type, entries)
        return when {
            entries.isEmpty() -> ""
            amount == 0 && type == PracticeType.TIMED -> texts.minutes(entries.sumOf { it.minutes ?: 0 })
            amount == 0 -> MARKDOWN_TICK
            else -> "$amount${minutes(entries, texts)}"
        }
    }
}

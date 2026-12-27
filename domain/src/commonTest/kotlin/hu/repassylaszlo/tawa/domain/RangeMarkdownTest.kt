package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class RangeMarkdownTest {
    private val from = LocalDate.parse("2026-12-01")
    private val to = LocalDate.parse("2026-12-10")

    private fun entry(day: String, slotId: Long?, value: Int? = null, status: EntryStatus = EntryStatus.COMPLETED) =
        Entry(practiceId = 1L, date = LocalDate.parse(day), slotId = slotId, status = status, value = value)

    private fun format(vararg practices: RangePractice, until: LocalDate = to) =
        RangeMarkdown.format(from, until, practices.toList(), EnglishMarkdownTexts)

    @Test
    fun `sittings and malas have their own table, with totals both ways`() {
        val tawa = RangePractice(
            "TAWA",
            PracticeType.TIMED,
            // An extra sitting has a negative slot id and counts like any other; a "No" does not.
            listOf(
                entry("2026-12-02", 1L), entry("2026-12-02", -1L), entry("2026-12-04", 2L),
                entry("2026-12-05", 1L, status = EntryStatus.MISSED),
            ),
        )
        val counted = listOf(entry("2026-12-02", 3L, 5), entry("2026-12-02", -1L, 2))
        val first = RangePractice("Mantra", PracticeType.COUNT, counted)
        val second = RangePractice("Refuge", PracticeType.COUNT, listOf(entry("2026-12-03", 4L, 10)))

        assertEquals(
            """
            |## Practice, 2026-12-01 to 2026-12-10
            |
            |### Timed sittings
            |
            || Day | TAWA |
            || --- | --- |
            || Wed 2 Dec | 2 |
            || Fri 4 Dec | 1 |
            || **Total** | **3** |
            |
            |**Total:** 3 sittings · practised on 2 of 10 days
            |
            |### Malas
            |
            || Day | Mantra | Refuge | Total |
            || --- | --- | --- | --- |
            || Wed 2 Dec | 7 |  | 7 |
            || Thu 3 Dec |  | 10 | 10 |
            || **Total** | **7** | **10** | **17** |
            |
            |**Total:** 17 malas · practised on 2 of 10 days
            |
            """.trimMargin(),
            format(tawa, first, second),
        )
    }

    @Test
    fun `minutes are added up where they are known`() {
        val tawa = RangePractice(
            "TAWA",
            PracticeType.TIMED,
            listOf(
                entry("2026-12-02", 1L).copy(minutes = 10), entry("2026-12-02", -1L).copy(minutes = 15),
                entry("2026-12-02", 2L), entry("2026-12-04", 1L),
            ),
        )
        val other = RangePractice("Other", PracticeType.TIMED, listOf(entry("2026-12-04", 3L).copy(minutes = 5)))

        val lines = format(tawa, other).lines()

        assertTrue("| Wed 2 Dec | 3 (25 min) |  | 3 (25 min) |" in lines)
        assertTrue("| Fri 4 Dec | 1 | 1 (5 min) | 2 (5 min) |" in lines)
        assertTrue("| **Total** | **4 (25 min)** | **1 (5 min)** | **5 (30 min)** |" in lines)
        assertTrue("**Total:** 5 sittings (30 min) · practised on 2 of 10 days" in lines)
    }

    @Test
    fun `nothing done says so instead of drawing an empty table`() {
        val missed = listOf(entry("2026-12-02", 1L, status = EntryStatus.MISSED))
        val unanswered = RangePractice("TAWA", PracticeType.TIMED, missed)

        assertEquals("## Practice, 2026-12-01 to 2026-12-10\n\nNothing recorded.\n", format(unanswered))
    }

    @Test
    fun `a sitting stopped early adds its minutes but is not counted`() {
        val stopped = entry("2026-12-02", -1L, status = EntryStatus.SKIPPED).copy(minutes = 3)
        val done = entry("2026-12-03", 1L).copy(minutes = 10)
        val next = stopped.copy(date = done.date)
        val skipped = entry("2026-12-04", 1L, status = EntryStatus.SKIPPED)

        val lines = format(RangePractice("TAWA", PracticeType.TIMED, listOf(stopped, done, next, skipped))).lines()

        assertTrue("| Wed 2 Dec | 3 min |" in lines)
        assertTrue("| Thu 3 Dec | 1 (13 min) |" in lines)
        assertTrue("| **Total** | **1 (16 min)** |" in lines)
        assertFalse(lines.any { "4 Dec" in it })
    }

    @Test
    fun `what is only done or not has its own table, without any minutes`() {
        // It was timed before, and one of its sittings was stopped early.
        val entries = listOf(
            entry("2026-12-02", 1L).copy(minutes = 10), entry("2026-12-02", -1L), entry("2026-12-03", -1L),
            entry("2026-12-04", -1L, status = EntryStatus.SKIPPED).copy(minutes = 3),
        )

        assertEquals(
            """
            |## Practice, 2026-12-01 to 2026-12-10
            |
            |### Done or not
            |
            || Day | Yoga |
            || --- | --- |
            || Wed 2 Dec | 2 |
            || Thu 3 Dec | 1 |
            || **Total** | **3** |
            |
            |**Total:** 3 times · practised on 2 of 10 days
            |
            """.trimMargin(),
            format(RangePractice("Yoga", PracticeType.UNTIMED, entries)),
        )
    }

    @Test
    fun `a range over New Year names the year of each day`() {
        val tawa = RangePractice("TAWA", PracticeType.TIMED, listOf(entry("2027-01-01", 1L)))

        assertTrue("| Fri 1 Jan 2027 | 1 |" in format(tawa, until = LocalDate.parse("2027-01-02")).lines())
    }

    @Test
    fun `a mantra without a number is ticked and a bar in a name does not split the cell`() {
        val lines = format(RangePractice("Om | Ah", PracticeType.COUNT, listOf(entry("2026-12-02", 1L)))).lines()

        assertTrue("| Day | Om \\| Ah |" in lines)
        assertTrue("| Wed 2 Dec | \u2713 |" in lines)
        assertFalse(lines.any { "null" in it })
    }
}

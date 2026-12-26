package hu.repassylaszlo.tawa.portability

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class ExportRangeTest {
    private val range = ExportRange(LocalDate.parse("2026-09-10"), LocalDate.parse("2026-09-20"))

    @Test
    fun `an end moves alone inside the range`() {
        val day = LocalDate.parse("2026-09-15")
        assertEquals(range.copy(from = day), range.with(RangeEnd.FROM, day))
        assertEquals(range.copy(to = day), range.with(RangeEnd.TO, day))
    }

    @Test
    fun `an end moved past the other takes it along`() {
        val later = LocalDate.parse("2026-09-25")
        assertEquals(ExportRange(later, later), range.with(RangeEnd.FROM, later))
        val earlier = LocalDate.parse("2026-09-01")
        assertEquals(ExportRange(earlier, earlier), range.with(RangeEnd.TO, earlier))
    }

    @Test
    fun `the file is named after its days`() {
        assertEquals("tawa-2026-09-10_2026-09-20.md", range.fileName)
    }
}

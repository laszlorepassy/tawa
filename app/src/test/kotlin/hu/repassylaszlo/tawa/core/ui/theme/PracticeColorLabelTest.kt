package hu.repassylaszlo.tawa.core.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals

class PracticeColorLabelTest {
    @Test
    fun `every preset carries its own accessible label`() {
        assertEquals(
            PracticePalette.ORDERED.size,
            PracticePalette.ORDERED.map { it.labelRes }.toSet().size,
            "two colours share one label, so a screen reader would announce them identically",
        )
    }
}

package hu.repassylaszlo.tawa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class TextSizeTest {
    @Test
    fun theStoredSizeIsReadWithinTheSteps() {
        assertEquals(100, TextSize.of(null))
        assertEquals(100, TextSize.of("large"))
        assertEquals(150, TextSize.of("150"))
        assertEquals(70, TextSize.of("1"))
        assertEquals(200, TextSize.of("900"))
    }

    @Test
    fun theStepsStopAtTheEnds() {
        assertEquals(90, TextSize.smaller(100))
        assertEquals(115, TextSize.larger(100))
        assertEquals(70, TextSize.smaller(70))
        assertEquals(200, TextSize.larger(200))
    }

    @Test
    fun theSystemsScaleIsKeptAndTheSumIsLimited() {
        assertEquals(1.5f, TextSize.fontScale(1f, 150))
        assertEquals(2f, TextSize.fontScale(1.5f, 200))
        assertEquals(2.5f, TextSize.fontScale(2.5f, 130))
        assertEquals(1.75f, TextSize.fontScale(2.5f, 70))
    }
}

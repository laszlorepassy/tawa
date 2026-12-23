package hu.repassylaszlo.tawa.desktop

import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val LAPTOP = Rectangle(0, 0, 1920, 1080)
private val PROJECTOR = Rectangle(1920, 0, 1280, 720)

class PresentationTest {
    private val notes = DeskWindow(Rectangle(-8, -8, 1936, 1056), framed = true)
    private val slides = DeskWindow(PROJECTOR, framed = false)

    private fun covers(vararg windows: DeskWindow) = coversAMonitor(windows.toList(), listOf(LAPTOP, PROJECTOR))

    @Test
    fun `slides on the projector count, whatever is on the PC`() = assertTrue(covers(notes, slides))

    @Test
    fun `a maximized window does not count`() =
        assertFalse(covers(notes, DeskWindow(Rectangle(1912, -8, 1296, 736), framed = true)))

    @Test
    fun `slides behind another window do not count`() =
        assertFalse(covers(DeskWindow(Rectangle(2000, 50, 1000, 600), framed = true), slides))

    @Test
    fun `a borderless window that leaves the taskbar free does not count`() =
        assertFalse(covers(DeskWindow(Rectangle(0, 0, 1920, 1032), framed = false)))
}

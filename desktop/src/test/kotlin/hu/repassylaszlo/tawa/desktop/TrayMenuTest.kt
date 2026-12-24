package hu.repassylaszlo.tawa.desktop

import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

private val MENU = Dimension(288, 145)

/** Without a taskbar of 48 at the bottom. */
private val FREE = Rectangle(0, 0, 1280, 752)

class TrayMenuTest {
    private fun place(x: Int, y: Int, free: Rectangle = FREE) = menuBounds(Point(x, y), MENU, free).also {
        assertEquals(MENU, it.size)
    }.location

    @Test
    fun `it opens above the pointer and to the right of it`() = assertEquals(Point(600, 555), place(600, 700))

    @Test
    fun `at the right edge it opens to the left`() = assertEquals(Point(912, 555), place(1200, 700))

    @Test
    fun `over an icon on the taskbar it stays above the taskbar`() = assertEquals(Point(812, 607), place(1100, 776))

    @Test
    fun `under a taskbar at the top it opens downwards`() =
        assertEquals(Point(600, 48), place(600, 20, Rectangle(0, 48, 1280, 752)))

    @Test
    fun `beside a taskbar on the left it stays off the taskbar`() =
        assertEquals(Point(48, 555), place(20, 700, Rectangle(48, 0, 1232, 800)))

    @Test
    fun `in the corner of the screen it is whole`() = assertEquals(Point(992, 607), place(1280, 800))

    @Test
    fun `on another screen it stays on that one`() {
        val left = Rectangle(-1920, -200, 1920, 1032)
        assertEquals(Point(-298, 655), place(-10, 800, left))
        assertEquals(Point(-1910, -190), place(-1910, -190, left))
    }
}

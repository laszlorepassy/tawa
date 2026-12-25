package hu.repassylaszlo.tawa.desktop

import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

class TrayImageTest {
    @Test
    fun `nothing light is left in the corners of the icon on Linux`() {
        val icon = ImageIO.read(TrayImageTest::class.java.getResourceAsStream("/tawa/tawa.png"))
        assertEquals(0, icon.getRGB(0, 0) ushr 24, "The icon itself has transparent corners.")
        for (size in listOf(24, 36, 48)) {
            val drawn = withoutTransparency(icon, size)
            val last = size - 1
            val edges = (0..last).flatMap { listOf(it to 0, it to last, 0 to it, last to it) }
            assertEquals(setOf(icon.getRGB(icon.width / 2, 1)), edges.map { (x, y) -> drawn.getRGB(x, y) }.toSet())
        }
    }
}

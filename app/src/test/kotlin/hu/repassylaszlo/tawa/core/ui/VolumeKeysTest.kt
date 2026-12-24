package hu.repassylaszlo.tawa.core.ui

import android.view.KeyEvent
import hu.repassylaszlo.tawa.core.ui.platform.VolumeKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VolumeKeysTest {
    private val keys = VolumeKeys()
    private var presses = 0
    private val listener: () -> Unit = { presses++ }

    private fun down(button: Int, repeatCount: Int = 0) = keys.take(button, KeyEvent.ACTION_DOWN, repeatCount)

    private fun up(button: Int) = keys.take(button, KeyEvent.ACTION_UP, 0)

    @Test
    fun `both buttons count once for each press, however long they are held`() {
        keys.listen(listener)
        for (button in listOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)) {
            assertTrue(down(button))
            assertTrue(down(button, repeatCount = 1))
            assertTrue(down(button, repeatCount = 2))
            assertTrue(up(button))
        }
        assertEquals(2, presses)
    }

    @Test
    fun `the volume is left to the system while no screen listens, and other keys always`() {
        assertFalse(down(KeyEvent.KEYCODE_VOLUME_UP))
        keys.listen(listener)
        assertFalse(down(KeyEvent.KEYCODE_BACK))
        keys.stop(listener)
        assertFalse(down(KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(0, presses)
    }

    @Test
    fun `a screen that leaves late does not silence the next one`() {
        keys.listen {}
        keys.listen(listener)
        keys.stop {}
        assertTrue(down(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(1, presses)
    }
}

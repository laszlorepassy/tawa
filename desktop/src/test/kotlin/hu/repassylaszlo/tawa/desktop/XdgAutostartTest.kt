package hu.repassylaszlo.tawa.desktop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class XdgAutostartTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val file: File get() = temporary.root.resolve("autostart/tawa.desktop")

    private fun autostart(appImage: String?, isTrial: Boolean = false) =
        Autostart(DataFolder(temporary.root.resolve("data"), isTrial), XdgAutostart(file, appImage))

    @Test
    fun `the switch makes and deletes the file`() {
        val autostart = autostart("/home/me/Tawa.AppImage")
        assertFalse(autostart.isOn())
        autostart.set(true)
        assertTrue(autostart.isOn())
        assertTrue("Exec=\"/home/me/Tawa.AppImage\" --tray" in file.readLines())
        autostart.set(false)
        assertFalse(autostart.isOn() || file.exists())
    }

    @Test
    fun `a new AppImage takes the place of the old one`() {
        autostart("/home/me/Tawa-1.AppImage").set(true)
        autostart("/home/me/Tawa-2.AppImage").refresh()
        assertEquals("\"/home/me/Tawa-2.AppImage\" --tray", XdgAutostart(file, null).stored())
    }

    @Test
    fun `what the desktop switched off stays off`() {
        val autostart = autostart("/home/me/Tawa.AppImage")
        autostart.set(true)
        file.appendText("X-GNOME-Autostart-enabled=false\n")
        autostart.refresh()
        assertFalse(autostart.isOn())
        autostart.set(true)
        assertTrue(autostart.isOn())
    }

    @Test
    fun `special characters of the path are escaped`() =
        assertEquals("\"/a b/100%%/\\\\\$x\" --tray", XdgAutostart(file, "/a b/100%/\$x").command)

    @Test
    fun `a trial run and one without an AppImage leave it alone`() {
        assertNull(XdgAutostart(file, null).command)
        assertFalse(autostart(null).isAvailable)
        val trial = autostart("/home/me/Tawa.AppImage", isTrial = true)
        trial.set(true)
        assertFalse(trial.isAvailable || file.exists())
    }
}

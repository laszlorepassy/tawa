package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.res.Configuration
import android.os.ParcelFileDescriptor
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.DarkColors
import hu.repassylaszlo.tawa.core.ui.theme.LightColors
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val NIGHT_MODE_TIMEOUT_MS = 10_000L
private const val NIGHT_MODE_POLL_INTERVAL_MS = 100L

/** `cmd uimode night <token>` */
private const val NIGHT_MODE_LIGHT = "no"
private const val NIGHT_MODE_DARK = "yes"

private val ACCEPTED_NIGHT_MODES = setOf("yes", "no", "auto", "custom", "custom_schedule", "custom_bedtime")

@RunWith(AndroidJUnit4::class)
class SystemThemeInstrumentedTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** As found, put back in [restoreNightMode]. */
    private lateinit var originalNightMode: String

    @Before
    fun rememberNightMode() {
        originalNightMode = readNightMode()
        assertTrue(
            "`cmd uimode night` reported \"$originalNightMode\", which is not a token it accepts " +
                "back — refusing to change the device's night mode without a restorable original.",
            originalNightMode in ACCEPTED_NIGHT_MODES,
        )
    }

    @After
    fun restoreNightMode() {
        writeNightMode(originalNightMode)
        val restored = when (originalNightMode) {
            NIGHT_MODE_DARK -> Configuration.UI_MODE_NIGHT_YES
            NIGHT_MODE_LIGHT -> Configuration.UI_MODE_NIGHT_NO
            else -> null
        }
        restored?.let { awaitNightModeFlag(it) }
    }

    @Test
    fun aLightPhoneGetsALightApp() {
        writeNightMode(NIGHT_MODE_LIGHT)
        awaitNightModeFlag(Configuration.UI_MODE_NIGHT_NO)
        assertChrome(LightColors.background, darkIcons = true)
    }

    @Test
    fun aDarkPhoneGetsADarkApp() {
        writeNightMode(NIGHT_MODE_DARK)
        awaitNightModeFlag(Configuration.UI_MODE_NIGHT_YES)
        assertChrome(DarkColors.background, darkIcons = false)
    }

    private fun assertChrome(background: Color, darkIcons: Boolean) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val window = TypedValue()
                activity.theme.resolveAttribute(android.R.attr.windowBackground, window, true)
                assertTrue("not a colour", window.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT)
                assertEquals("window background", background.toArgb(), window.data)
                val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                assertEquals("status bar icons", darkIcons, bars.isAppearanceLightStatusBars)
                assertEquals("navigation bar icons", darkIcons, bars.isAppearanceLightNavigationBars)
            }
        }
    }

    private fun readNightMode(): String = shell("cmd uimode night").substringAfterLast(':').trim()

    private fun writeNightMode(mode: String) {
        shell("cmd uimode night $mode")
    }

    /** The change reaches this process asynchronously. */
    private fun awaitNightModeFlag(expected: Int) {
        val deadline = System.currentTimeMillis() + NIGHT_MODE_TIMEOUT_MS
        while (nightModeFlag() != expected && System.currentTimeMillis() < deadline) {
            Thread.sleep(NIGHT_MODE_POLL_INTERVAL_MS)
        }
        assertEquals(
            "The device's night-mode flag did not become $expected within ${NIGHT_MODE_TIMEOUT_MS}ms.",
            expected,
            nightModeFlag(),
        )
    }

    private fun nightModeFlag(): Int =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

    private fun shell(command: String): String {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes().decodeToString() }
    }
}

package hu.repassylaszlo.tawa.core.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Marks what `app/build.gradle.kts` leaves out of a test run unless `-Pscreens` is given. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class ScreensOnly

@ScreensOnly
class ScreensRealRenderTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun renderTemplates() = render("ScreenTemplates") { SampleScreens.Templates() }

    @Test
    fun renderReminders() = render("ScreenReminders") { SampleScreens.Reminders() }

    @Test
    fun renderDarkReminders() = render("ScreenDarkReminders", dark = true) { SampleScreens.Reminders() }

    @Test
    fun renderHungarianReminders() = render("ScreenHungarianReminders") {
        InHungarian { SampleScreens.Reminders(banners = true) }
    }

    @Test
    fun renderTimer() = render("ScreenTimer") { SampleScreens.Timer() }

    @Test
    fun renderDarkTimer() = render("ScreenDarkTimer", dark = true) { SampleScreens.Timer() }

    @Test
    fun renderRunningTimer() = render("ScreenRunningTimer") { SampleScreens.RunningTimer() }

    @Test
    fun renderDarkRunningTimer() = render("ScreenDarkRunningTimer", dark = true) { SampleScreens.RunningTimer() }

    @Test
    fun renderStatistics() = render("ScreenStatistics") { SampleScreens.Statistics() }

    @Test
    fun renderHungarianStatistics() = render("ScreenHungarianStatistics") { InHungarian { SampleScreens.Statistics() } }

    @Test
    fun renderDarkHungarianStatistics() = render("ScreenDarkHungarianStatistics", dark = true) {
        InHungarian { SampleScreens.Statistics() }
    }

    @Test
    fun renderMantras() = render("ScreenMantras") { SampleScreens.Mantras() }

    @Test
    fun renderHungarianMantras() = render("ScreenHungarianMantras") {
        InHungarian { SampleScreens.Mantras() }
    }

    @Test
    fun renderHungarianMantrasWithLargeText() = render("ScreenHungarianMantrasLarge", fontScale = 1.5f) {
        InHungarian { SampleScreens.Mantras() }
    }

    @Test
    fun renderDarkHungarianMantras() = render("ScreenDarkHungarianMantras", dark = true) {
        InHungarian { SampleScreens.Mantras() }
    }

    @Test
    fun renderHungarianMantraCounter() = render("ScreenHungarianMantraCounter") {
        InHungarian { SampleScreens.MantraCounter() }
    }

    @Test
    fun renderDarkHungarianMantraCounter() = render("ScreenDarkHungarianMantraCounter", dark = true) {
        InHungarian { SampleScreens.MantraCounter() }
    }

    @Test
    fun renderHungarianMenu() = render("ScreenHungarianMenu") { InHungarian { SampleScreens.OpenMenu() } }

    @Test
    fun renderDarkHungarianMenu() = render("ScreenDarkHungarianMenu", dark = true) {
        InHungarian { SampleScreens.OpenMenu() }
    }

    @Test
    fun renderHungarianMantraOrder() = render("ScreenHungarianMantraOrder") {
        InHungarian { SampleScreens.MantraOrder() }
    }

    @Test
    fun renderHungarianNewMantra() = render("ScreenHungarianNewMantra", dialog = true) {
        InHungarian { SampleScreens.NewMantra() }
    }

    @Test
    fun renderSettings() = render("ScreenSettings") { SampleScreens.Settings(AppLanguage.SYSTEM) }

    @Test
    fun renderHungarianSettings() = render("ScreenHungarianSettings") {
        InHungarian { SampleScreens.Settings(AppLanguage.HUNGARIAN) }
    }

    @Test
    fun renderDarkSettings() = render("ScreenDarkSettings", dark = true) { SampleScreens.Settings(AppLanguage.SYSTEM) }

    @Test
    fun renderAbout() = render("ScreenAbout") { SampleScreens.About() }

    @Test
    fun renderHungarianAbout() = render("ScreenHungarianAbout") { InHungarian { SampleScreens.About() } }

    @Test
    fun renderHungarianExport() = render("ScreenHungarianExport", dialog = true) {
        InHungarian { SampleScreens.Export() }
    }

    @Test
    fun renderHungarianTemplates() = render("ScreenHungarianTemplates") { InHungarian { SampleScreens.Templates() } }

    @Test
    fun renderEditor() = render("ScreenEditor") { SampleScreens.Editor() }

    @Test
    fun renderHungarianEditor() = render("ScreenHungarianEditor") {
        InHungarian { SampleScreens.Editor(untouchedNew = true) }
    }

    @Test
    fun renderPractices() = render("ScreenPractices") { SampleScreens.Practices() }

    @Test
    fun renderOnboardingPermissions() = render("ScreenPermissions") { SampleScreens.OnboardingPermissions() }

    private fun render(
        logTag: String,
        dialog: Boolean = false,
        dark: Boolean = false,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        composeTestRule.setContent {
            val phone = Configuration(LocalConfiguration.current).apply {
                val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            }
            CompositionLocalProvider(
                LocalConfiguration provides phone,
                LocalDensity provides Density(RENDER_DENSITY, fontScale),
            ) {
                TawaTheme {
                    Box(Modifier.size(RENDER_WIDTH_DP.dp, RENDER_HEIGHT_DP.dp).testTag(RENDER_TAG)) { content() }
                }
            }
        }

        val node = composeTestRule.onNode(if (dialog) isDialog() else hasTestTag(RENDER_TAG))
        val bitmap = node.captureSlowFrame().asAndroidBitmap()
        if (!dialog) {
            assertEquals("$logTag is dark", dark, Color(bitmap.getPixel(0, bitmap.height / 2)).luminance() < HALF)
        }
        val encoded = ByteArrayOutputStream().use { bytes ->
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, bytes)
            Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        }
        val chunks = encoded.chunked(LOG_CHUNK_SIZE)
        chunks.forEachIndexed { index, chunk -> Log.i(logTag, "${index + 1}/${chunks.size}:$chunk") }
    }

    private companion object {
        const val RENDER_TAG = "screen-real-render"
        const val RENDER_DENSITY = 2.625f
        const val RENDER_WIDTH_DP = 360
        const val RENDER_HEIGHT_DP = 800
        const val HALF = 0.5f
        const val LOG_CHUNK_SIZE = 3_000
        const val PNG_QUALITY = 100
    }
}

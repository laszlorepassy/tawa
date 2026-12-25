package hu.repassylaszlo.tawa.desktop

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.IntervalGong
import hu.repassylaszlo.tawa.reminding.SittingMoment
import hu.repassylaszlo.tawa.reminding.SittingSignal
import hu.repassylaszlo.tawa.reminding.SittingText
import hu.repassylaszlo.tawa.reminding.SittingTextChoice
import java.io.File
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val SETTINGS_FILE = "settings.preferences_pb"

/**
 * Opens the settings as the version of 2026-12-24 stored them. The names and the values are written out here on
 * purpose: a test that takes them from the code would not notice that they were renamed, and the users' settings lost.
 */
class SettingsUpgradeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `everything that was changed stays so`() = runBlocking {
        val stored = switches(isOn = true) + mapOf<Preferences.Key<*>, Any>(
            Pair(intPreferencesKey("sitting_preparation_seconds"), 20),
            Pair(stringPreferencesKey("sitting_signal"), "CHIME_AND_VIBRATION"),
            Pair(stringPreferencesKey("sitting_interval_gong"), "EVERY_15"),
            Pair(stringPreferencesKey("sitting_sound_start"), "GONG"),
            Pair(stringPreferencesKey("sitting_sound_end"), "TINGSHA"),
            Pair(stringPreferencesKey("sitting_text_opening_own"), "Az én menedékem\n\nkét sorban "),
            Pair(stringPreferencesKey("sitting_text_dedication_own"), "Minden lény javára."),
            Pair(stringPreferencesKey("windows_language"), "HUNGARIAN"),
            Pair(stringPreferencesKey("windows_theme"), "DARK"),
        )
        upgraded(stored) { app ->
            val sittings = app.graph.sittingSettings
            assertEquals(true, sittings.doNotDisturb.first())
            assertEquals(SittingSignal.CHIME_AND_VIBRATION, sittings.signal.first())
            assertEquals(20, sittings.preparationSeconds.first())
            assertEquals(IntervalGong.EVERY_15, sittings.intervalGong.first())
            assertEquals(
                mapOf(SittingMoment.START to GongSound.GONG, SittingMoment.END to GongSound.TINGSHA),
                sittings.sounds.first(),
            )
            assertEquals(
                mapOf(
                    SittingText.OPENING to SittingTextChoice(true, "Az én menedékem\n\nkét sorban "),
                    SittingText.DEDICATION to SittingTextChoice(true, "Minden lény javára."),
                ),
                sittings.texts.first(),
            )
            assertEquals(
                DesktopChoices(AppLanguage.HUNGARIAN, ThemeChoice.DARK, paused = true),
                app.graph.settings.choices.value,
            )
        }
    }

    @Test
    fun `what was turned off stays off`() = runBlocking {
        upgraded(switches(isOn = false)) { app ->
            assertEquals(false, app.graph.sittingSettings.doNotDisturb.first())
            assertEquals(textsOff(), app.graph.sittingSettings.texts.first())
            assertEquals(DesktopChoices(reminderGong = false, sittingGong = false), app.graph.settings.choices.value)
        }
    }

    @Test
    fun `what was never set has its earlier default, and the texts are off`() = runBlocking {
        upgraded(emptyMap()) { app ->
            val sittings = app.graph.sittingSettings
            assertEquals(false, sittings.doNotDisturb.first())
            assertEquals(SittingSignal.CHIME, sittings.signal.first())
            assertEquals(0, sittings.preparationSeconds.first())
            assertEquals(IntervalGong.OFF, sittings.intervalGong.first())
            assertEquals(SittingMoment.entries.associateWith { GongSound.SMALL_BOWL }, sittings.sounds.first())
            assertEquals(textsOff(), sittings.texts.first())
            assertEquals(DesktopChoices(), app.graph.settings.choices.value)
        }
    }

    private fun textsOff() = SittingText.entries.associateWith { SittingTextChoice(false) }

    private fun switches(isOn: Boolean): Map<Preferences.Key<*>, Any> = listOf(
        "sitting_do_not_disturb", "sitting_text_opening", "sitting_text_dedication", "windows_reminder_gong",
        "windows_sitting_gong", "windows_reminders_paused", "update_check", "onboarding_done",
    ).associate { Pair(booleanPreferencesKey(it), isOn) }

    /** Runs [check] in the app of today, which must not have rewritten anything by the end. */
    private suspend fun upgraded(stored: Map<Preferences.Key<*>, Any>, check: suspend (TestApp) -> Unit) {
        val file = File(folder.root, SETTINGS_FILE)
        withStore(file) { store ->
            store.edit { new ->
                @Suppress("UNCHECKED_CAST")
                stored.forEach { (key, value) -> new[key as Preferences.Key<Any>] = value }
            }
        }
        TestApp(folder.root, now = LocalTime.NOON).use { app ->
            check(app)
            app.tick()
            // The backup only reads them.
            app.graph.exporter.buildBackup()
        }
        // Neither the stored nor the default settings make a file by themselves.
        if (!file.exists()) return assertEquals(emptyMap(), stored)
        // The app may not have let go of its own file yet.
        val opened = file.copyTo(File(folder.newFolder(), SETTINGS_FILE))
        withStore(opened) { store ->
            assertEquals(stored, store.data.first().asMap().filterKeys(stored::containsKey))
        }
    }

    private suspend fun withStore(file: File, use: suspend (DataStore<Preferences>) -> Unit) {
        val job = Job()
        use(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file })
        job.cancelAndJoin()
    }
}

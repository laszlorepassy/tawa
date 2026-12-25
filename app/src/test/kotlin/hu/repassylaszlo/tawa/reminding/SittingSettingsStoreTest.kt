package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.practice.PracticePreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SETTINGS_FILE_NAME = "sitting_settings_test.preferences_pb"

/** A sitting chimes at its two ends only, and leaves Do Not Disturb alone, until the owner chooses otherwise. */
class SittingSettingsStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `the defaults hold before any setting is written, and the choices persist`() = runBlocking {
        val store = SittingSettingsStore(
            PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
        )
        assertFalse(store.currentDoNotDisturb())
        SittingMoment.entries.forEach { moment ->
            assertEquals(SittingCue(SittingSignal.CHIME, GongSound.SMALL_BOWL), store.currentCue(moment))
        }

        assertEquals(IntervalGong.OFF, store.intervalGong.first())

        val none = SittingTextChoice()
        assertEquals(mapOf(SittingText.OPENING to none, SittingText.DEDICATION to none), store.texts.first())

        store.setTextShown(SittingText.DEDICATION, true)
        store.setOwnText(SittingText.DEDICATION, "For all")
        assertEquals(SittingTextChoice(true, "For all"), store.texts.first()[SittingText.DEDICATION])
        assertEquals(none, store.texts.first()[SittingText.OPENING])
        store.setOwnText(SittingText.DEDICATION, null)
        assertEquals(SittingTextChoice(true), store.texts.first()[SittingText.DEDICATION])
        store.setIntervalGong(IntervalGong.EVERY_15)
        assertEquals(IntervalGong.EVERY_15, store.intervalGong.first())
        store.setDoNotDisturb(true)
        assertTrue(store.currentDoNotDisturb())
        store.setSignal(SittingSignal.VIBRATION)
        store.setSound(SittingMoment.END, GongSound.TINGSHA)
        assertEquals(SittingCue(SittingSignal.VIBRATION, GongSound.SMALL_BOWL), store.currentCue(SittingMoment.START))
        assertEquals(SittingCue(SittingSignal.VIBRATION, GongSound.TINGSHA), store.currentCue(SittingMoment.END))
        store.setSound(SittingMoment.START, GongSound.GONG)
        assertEquals(
            mapOf(SittingMoment.START to GongSound.GONG, SittingMoment.END to GongSound.TINGSHA),
            store.sounds.first(),
        )
    }

    @Test
    fun `a saved set brings back how the timer was, and leaves a wording it does not show`() = runBlocking {
        val store = SittingSettingsStore(
            PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
        )
        store.setIntervalGong(IntervalGong.HALFWAY)
        store.setSound(SittingMoment.END, GongSound.GONG)
        store.setTextShown(SittingText.OPENING, true)
        store.setOwnText(SittingText.OPENING, "Om")
        store.setOwnText(SittingText.DEDICATION, "For all")
        store.saveSet(SittingSet("Morning", 20, 1, "TAWA", store.setup.first()))
        val saved = store.sets.first().single()

        store.setIntervalGong(IntervalGong.OFF)
        store.setSound(SittingMoment.END, GongSound.TINGSHA)
        store.setTextShown(SittingText.OPENING, false)
        store.setTextShown(SittingText.DEDICATION, true)
        store.use(saved.setup)
        assertEquals(saved.setup, store.setup.first())
        assertEquals(SittingTextChoice(true, "Om"), store.texts.first()[SittingText.OPENING])
        assertEquals(SittingTextChoice(false, "For all"), store.texts.first()[SittingText.DEDICATION])

        store.saveSet(SittingSet("Evening", 5))
        store.saveSet(SittingSet("Morning", 30))
        assertEquals(listOf("Morning" to 30, "Evening" to 5), store.sets.first().map { it.name to it.minutes })
        store.deleteSet("Morning")
        assertEquals(listOf("Evening"), store.sets.first().map { it.name })
    }

    @Test
    fun `a set of another version is read, and its practice found by its name`() {
        val text = """[{"name": "A", "minutes": 7, "practiceId": 1, "practiceName": "TAWA", "new": 1,
            "setup": {"intervalGong": "EVERY_7", "endSound": "GONG"}}]"""
        val set = sittingSets(text).single()
        assertEquals(SittingSetup(endSound = GongSound.GONG), set.setup)
        val tawa = PracticePreset.TAWA.practice.toPractice("TAWA", Instant.EPOCH)
        assertEquals(5L, set.practiceAmong(listOf(tawa.copy(id = 1, name = "Other"), tawa.copy(id = 5)))?.id)
        assertEquals(null, set.practiceAmong(listOf(tawa.copy(id = 1, name = "Other"))))
        assertEquals(emptyList<SittingSet>(), sittingSets("no"))
    }
}

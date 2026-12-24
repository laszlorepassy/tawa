package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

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

        assertEquals(0, store.preparationSeconds.first())
        assertEquals(IntervalGong.OFF, store.intervalGong.first())

        val none = SittingTextChoice()
        assertEquals(mapOf(SittingText.OPENING to none, SittingText.DEDICATION to none), store.texts.first())

        store.setTextShown(SittingText.DEDICATION, true)
        store.setOwnText(SittingText.DEDICATION, "For all")
        assertEquals(SittingTextChoice(true, "For all"), store.texts.first()[SittingText.DEDICATION])
        assertEquals(none, store.texts.first()[SittingText.OPENING])
        store.setOwnText(SittingText.DEDICATION, null)
        assertEquals(SittingTextChoice(true), store.texts.first()[SittingText.DEDICATION])
        store.setPreparationSeconds(20)
        assertEquals(20, store.preparationSeconds.first())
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
}

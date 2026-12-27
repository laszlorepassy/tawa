package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.domain.model.Practice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val SETTINGS_FILE_NAME = "sitting_settings_test.preferences_pb"

/** When two practices were made, which is what their setups are kept by. */
private val A = Instant.fromEpochSeconds(0)
private val B = Instant.fromEpochSeconds(0).plus(1.seconds)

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
        assertEquals(SittingSetups(), store.setups.first())
        assertEquals(SittingCue(SittingSignal.CHIME, GongSound.SMALL_BOWL), SittingSetup().cue(SittingMoment.END))
        assertEquals(emptyMap(), store.wordings.first())

        store.setWording(SittingText.DEDICATION, "For all")
        assertEquals(mapOf(SittingText.DEDICATION to "For all"), store.wordings.first())
        store.setWording(SittingText.DEDICATION, null)
        assertEquals(emptyMap(), store.wordings.first())
        store.setDoNotDisturb(true)
        assertTrue(store.currentDoNotDisturb())
        store.change(null, SetupChoices(signal = SittingSignal.VIBRATION, dedication = true))
        store.change(null, SetupChoices.ofSound(SittingMoment.END, GongSound.TINGSHA))
        val general = SittingSetup(SittingSignal.VIBRATION, endSound = GongSound.TINGSHA, dedication = true)
        assertEquals(SittingSetups(general), store.setups.first())
    }

    @Test
    fun `a practice keeps what was chosen for it, and has the general setup for the rest`() = runBlocking {
        val store = SittingSettingsStore(
            PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
        )
        store.change(A.toString(), SetupChoices(intervalGong = IntervalGong.HALFWAY, opening = true))
        store.change(A.toString(), SetupChoices(opening = false))
        store.change(A.toString(), SetupChoices(minutes = 20, practiceMinutes = 5))
        store.change(null, SetupChoices(startSound = GongSound.GONG, opening = true))

        val setups = store.setups.first()
        assertEquals(SittingSetup(startSound = GongSound.GONG, opening = true), setups.of(B.toString()))
        assertEquals(setups.of(B.toString()), setups.of(null))
        assertEquals(
            SittingSetup(startSound = GongSound.GONG, intervalGong = IntervalGong.HALFWAY, opening = false),
            setups.of(A.toString()),
        )
        assertEquals(20, setups.chosenLength(practice(A, timerMinutes = 5)))
        // Changed since in the editor of the practice.
        assertNull(setups.chosenLength(practice(A, timerMinutes = 10)))
        assertNull(setups.chosenLength(practice(B, timerMinutes = 5)))
        store.forgetLengths(setOf(A.toString()))
        assertEquals(
            SetupChoices(intervalGong = IntervalGong.HALFWAY, opening = false),
            store.setups.first().own[A.toString()],
        )
    }

    @Test
    fun `the setups of another version are read, and the unreadable are none`() {
        val text = """{"a": {"minutes": 7, "new": 1, "intervalGong": "EVERY_7", "endSound": "GONG"}}"""
        assertEquals(mapOf("a" to SetupChoices(minutes = 7, endSound = GongSound.GONG)), storedSetups(text))
        listOf("no", "[]", """{"a": 1}""", null).forEach { assertEquals(emptyMap(), storedSetups(it)) }
    }

    private fun practice(createdAt: Instant, timerMinutes: Int) = Practice(
        id = 1, name = "TAWA", colorArgb = 0, notes = null, archived = false, archivedAt = null,
        createdAt = createdAt, timerMinutes = timerMinutes,
    )

    private fun storedSetups(text: String?): Map<String, SetupChoices> = runBlocking {
        val file = tempFolder.newFolder().resolve(SETTINGS_FILE_NAME)
        val store = PreferenceDataStoreFactory.create(produceFile = { file })
        store.edit { if (text != null) it[stringPreferencesKey("sitting_practice_setups")] = text }
        SittingSettingsStore(store).setups.first().own
    }
}

package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val SETTINGS_FILE_NAME = "sitting_settings_test.preferences_pb"

/** A sitting chimes and leaves Do Not Disturb alone until the owner chooses otherwise. */
class SittingSettingsStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `the defaults hold before any setting is written, and the choices persist`() = runBlocking {
        val store = SittingSettingsStore(
            PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
        )
        assertFalse(store.currentDoNotDisturb())
        assertEquals(SittingSignal.CHIME, store.currentSignal())

        store.setDoNotDisturb(true)
        assertTrue(store.currentDoNotDisturb())
        store.setSignal(SittingSignal.VIBRATION)
        assertEquals(SittingSignal.VIBRATION, store.currentSignal())
    }
}

package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val SETTINGS_FILE_NAME = "sitting_settings_test.preferences_pb"

/** Do Not Disturb during a sitting is off until the owner turns it on. */
class SittingSettingsStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `off before any setting is written, and the choice persists`() = runBlocking {
        val store = SittingSettingsStore(
            PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
        )
        assertFalse(store.currentDoNotDisturb())

        store.setDoNotDisturb(true)
        assertTrue(store.currentDoNotDisturb())
    }
}

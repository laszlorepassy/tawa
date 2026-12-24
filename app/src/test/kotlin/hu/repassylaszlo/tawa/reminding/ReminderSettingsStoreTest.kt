package hu.repassylaszlo.tawa.reminding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val SETTINGS_FILE_NAME = "reminder_settings_test.preferences_pb"

class ReminderSettingsStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newStore() = ReminderSettingsStore(
        PreferenceDataStoreFactory.create(produceFile = { tempFolder.newFile(SETTINGS_FILE_NAME) }),
    )

    @Test
    fun `onboarding defaults to not done and stays done once recorded`() = runBlocking {
        val store = newStore()
        assertFalse(store.onboardingDone.first())
        assertFalse(store.defaultPracticeOffered.first())

        store.setOnboardingDone(presetsSkipped = false)

        assertTrue(store.onboardingDone.first())
        // It was among the ticks of the first page.
        assertTrue(store.defaultPracticeOffered.first())
    }

    @Test
    fun `hasRequestedNotificationPermission defaults false and flips permanently after recording`() = runBlocking {
        val store = newStore()
        assertFalse(store.hasRequestedNotificationPermission())

        store.recordRequestedNotificationPermission()

        assertTrue(store.hasRequestedNotificationPermission())
    }
}

package hu.repassylaszlo.tawa.reminding

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.appLanguage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val OCCURRENCE_ID = 9001L

private const val HUNGARIAN_OCCURRENCE_ID = 9_417L
private const val GRANT_TIMEOUT_MS = 5_000L
private const val GRANT_POLL_INTERVAL_MS = 50L

@RunWith(AndroidJUnit4::class)
class NotificationPosterInstrumentedTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val poster = NotificationPoster(context)
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun grantNotificationPermission() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        // `NotificationManager` learns of the grant a little later.
        val deadline = System.currentTimeMillis() + GRANT_TIMEOUT_MS
        while (!manager.areNotificationsEnabled() && System.currentTimeMillis() < deadline) {
            Thread.sleep(GRANT_POLL_INTERVAL_MS)
        }
    }

    @Test
    fun postsAVisibleNotificationWithoutButtonsWhenEnabled() = runBlocking {
        assertTrue(
            "POST_NOTIFICATIONS was granted in @Before, so notifications must be enabled here",
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
        )

        assertTrue(
            "postReminder must report a real post when notifications are enabled",
            poster.postReminder(OCCURRENCE_ID, "Meditate"),
        )

        val posted = awaitPosted(OCCURRENCE_ID)
        assertTrue("No buttons: the question is in the app", posted.notification.actions.isNullOrEmpty())
        assertEquals("Meditate", posted.notification.title())
        assertNull("A reminder says the practice's name and nothing else", posted.notification.text())
        assertTrue(
            "The posted notification must carry a content PendingIntent so tapping its body opens the app",
            posted.notification.contentIntent != null,
        )
    }

    @Test
    fun aReminderSpeaksTheLanguageChosenInTheApp(): Unit = runBlocking {
        context.appLanguage = AppLanguage.HUNGARIAN
        try {
            poster.postReminder(HUNGARIAN_OCCURRENCE_ID, "TAWA")
        } finally {
            context.appLanguage = AppLanguage.SYSTEM
        }

        val posted = awaitPosted(HUNGARIAN_OCCURRENCE_ID).notification
        assertEquals("TAWA", posted.title())
        assertTrue("The reminder has no buttons, in any language", posted.actions.isNullOrEmpty())
    }

    @Test
    fun theEndOfASittingIsTitledByItsPractice() {
        onMain { TimerEndAlarm.signal(context, "TAWA", SittingCue(SittingSignal.VIBRATION)) }
        val deadline = System.currentTimeMillis() + GRANT_TIMEOUT_MS
        fun ended() = manager.activeNotifications.map { it.notification }.firstOrNull {
            it.title() == "TAWA" && it.text() == context.getString(R.string.timer_done)
        }
        while (ended() == null && System.currentTimeMillis() < deadline) Thread.sleep(GRANT_POLL_INTERVAL_MS)
        val found = ended()
        onMain { TimerEndAlarm.silence(context, endAt = 0) }
        assertTrue("The end must carry the practice's name", found != null)
    }

    @Test
    fun theEndChimesAtAlarmVolumeUntilItIsSilenced() {
        val audio = context.getSystemService(AudioManager::class.java)
        fun chimes() = audio.activePlaybackConfigurations.any {
            it.audioAttributes.usage == AudioAttributes.USAGE_ALARM
        }
        fun await(chiming: Boolean) {
            val deadline = System.currentTimeMillis() + GRANT_TIMEOUT_MS
            while (chimes() != chiming && System.currentTimeMillis() < deadline) Thread.sleep(GRANT_POLL_INTERVAL_MS)
            assertEquals(chiming, chimes())
        }

        onMain { SittingService.start(context, "TAWA", endAt = 0) }
        // Runs once the service, which comes up on the same thread, is there.
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        onMain { TimerEndAlarm.signal(context, "TAWA", SittingCue(SittingSignal.CHIME)) }
        await(chiming = true)
        onMain { TimerEndAlarm.silence(context, endAt = 0) }
        await(chiming = false)
    }

    private fun onMain(action: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(action)

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    /** An `Intent` can only be inspected on a device: the unit tests' `android.jar` has no method bodies. */
    @Test
    fun reminderTapIntentTargetsMainActivitySingleTopWithTheMarkerExtra() {
        val intent = reminderTapIntent(context, OCCURRENCE_ID)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(Intent.FLAG_ACTIVITY_SINGLE_TOP, intent.flags)
        assertTrue(intent.getBooleanExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, false))
        assertEquals(OCCURRENCE_ID, intent.occurrenceId)
    }

    /** A posted notification is not visible in `activeNotifications` at once. */
    private fun awaitPosted(occurrenceId: Long): StatusBarNotification {
        val id = occurrenceId.toInt()
        val deadline = System.currentTimeMillis() + GRANT_TIMEOUT_MS
        var found = manager.activeNotifications.firstOrNull { it.id == id }
        while (found == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(GRANT_POLL_INTERVAL_MS)
            found = manager.activeNotifications.firstOrNull { it.id == id }
        }
        return requireNotNull(found) {
            "No notification with id $id appeared within ${GRANT_TIMEOUT_MS}ms of postReminder, " +
                "while areNotificationsEnabled() was true"
        }
    }
}

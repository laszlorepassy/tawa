package hu.repassylaszlo.tawa.reminding

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val YES_OCCURRENCE_ID = 9101L
private const val UNTIMED_OCCURRENCE_ID = 9102L
private const val LATER_OCCURRENCE_ID = 9103L
private const val SEND_TIMEOUT_SECONDS = 5L
private const val POLL_TIMEOUT_MS = 5_000L
private const val POLL_INTERVAL_MS = 50L

@RunWith(AndroidJUnit4::class)
class NotificationActionWiringInstrumentedTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val poster = NotificationPoster(context)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val workManager = WorkManager.getInstance(context)

    @Before
    fun grantNotificationPermission() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        while (!notificationManager.areNotificationsEnabled() &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(POLL_INTERVAL_MS)
        }
        assertTrue(
            "POST_NOTIFICATIONS was granted but NotificationManager still reports notifications " +
                "disabled after ${POLL_TIMEOUT_MS}ms; the post would be suppressed and the action " +
                "lookup would fail for a reason unrelated to the wiring under test",
            notificationManager.areNotificationsEnabled(),
        )
    }

    @Test
    fun tappingYesReachesActionReceiverAndEnqueuesAnswerWork() {
        val action = postAndFindAction(YES_OCCURRENCE_ID, R.string.notification_action_yes)

        send(action)

        // The answer, and the sync after it.
        assertEquals(2, awaitWorkInfos("answer-$YES_OCCURRENCE_ID").size)
    }

    /** There is nothing to time or to ask, so no screen opens. */
    @Test
    fun yesToAnUntimedPracticeIsRecordedWithoutAScreen() {
        val yes = R.string.notification_action_yes
        val action = postAndFindAction(UNTIMED_OCCURRENCE_ID, yes, PracticeType.UNTIMED)

        assertTrue(action.actionIntent.isBroadcast)
        send(action)

        assertEquals(2, awaitWorkInfos("answer-$UNTIMED_OCCURRENCE_ID").size)
    }

    /** The time stays open: the notification goes, and nothing is recorded. */
    @Test
    fun laterOnlyPutsTheNotificationAway() {
        val action = postAndFindAction(LATER_OCCURRENCE_ID, R.string.notification_action_later)

        send(action)

        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        while (isShown(LATER_OCCURRENCE_ID) && System.currentTimeMillis() < deadline) Thread.sleep(POLL_INTERVAL_MS)
        assertTrue("The notification is still there", !isShown(LATER_OCCURRENCE_ID))
        assertEquals(0, workManager.getWorkInfosForUniqueWork("answer-$LATER_OCCURRENCE_ID").get().size)
    }

    private fun isShown(occurrenceId: Long) =
        notificationManager.activeNotifications.any { it.id == occurrenceId.toInt() }

    private fun postAndFindAction(
        occurrenceId: Long,
        labelRes: Int,
        type: PracticeType = PracticeType.TIMED,
    ): Notification.Action {
        runBlocking { poster.postReminder(occurrenceId, "Meditate", type) }
        val posted = awaitPosted(occurrenceId)
        val label = context.getString(labelRes)
        return posted.notification.actions.first { it.title == label }
    }

    /** A posted notification is not visible in `activeNotifications` at once. */
    private fun awaitPosted(occurrenceId: Long): StatusBarNotification {
        val id = occurrenceId.toInt()
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        var found = notificationManager.activeNotifications.firstOrNull { it.id == id }
        while (found == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MS)
            found = notificationManager.activeNotifications.firstOrNull { it.id == id }
        }
        return requireNotNull(found) {
            "No notification with id $id appeared within ${POLL_TIMEOUT_MS}ms of postReminder, " +
                "while areNotificationsEnabled() was true"
        }
    }

    /** Sends the real `PendingIntent`, as a tap does, and waits until `ActionReceiver.onReceive()` has returned. */
    private fun send(action: Notification.Action) {
        val latch = CountDownLatch(1)
        action.actionIntent.send(context, 0, null, { _, _, _, _, _ -> latch.countDown() }, null)
        assertTrue(
            "PendingIntent.OnFinished never fired — the broadcast was not delivered",
            latch.await(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS),
        )
    }

    /** `WorkManager` makes a new request visible asynchronously. */
    private fun awaitWorkInfos(uniqueWorkName: String): List<WorkInfo> {
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        var infos = workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
        while (infos.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MS)
            infos = workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
        }
        return infos
    }
}

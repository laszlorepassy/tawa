package hu.repassylaszlo.tawa.e2e

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.EntryPointAccessors
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.open
import hu.repassylaszlo.tawa.core.di.ReminderSettingsDataStoreEntryPoint
import hu.repassylaszlo.tawa.reminding.ActionIntentContract
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.ReminderFireReceiver

private const val POLL_TIMEOUT_MS = 15_000L
private const val POLL_INTERVAL_MS = 50L
private const val STATE_ARMED = "ARMED"

private const val NEGATIVE_POLL_TIMEOUT_MS = 3_000L

class CoreFlowTestFixture(private val context: Context) {
    val database: AppDatabase = AppDatabase.open(context)

    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private val settings: DataStore<Preferences> =
        EntryPointAccessors.fromApplication(context, ReminderSettingsDataStoreEntryPoint::class.java)
            .reminderSettingsDataStore()

    /** Clears everything a previous test could have left behind. */
    suspend fun reset() {
        database.practiceDao().deleteAll()
        database.syncDao().deleteAllItems()
        notificationManager.cancelAll()
        settings.edit { it.clear() }
    }

    /** Starts the app past the onboarding, without the default practice unless it is still to be offered. */
    suspend fun seedOnboardingDone(defaultPracticeOffered: Boolean = true) {
        settings.edit {
            it[ReminderSettingsStore.ONBOARDING_DONE_KEY] = true
            it[ReminderSettingsStore.DEFAULT_PRACTICE_OFFERED_KEY] = defaultPracticeOffered
        }
    }

    suspend fun practiceNamed(name: String): PracticeEntity? =
        database.practiceDao().findAllSnapshot().firstOrNull { it.name == name }

    suspend fun requirePracticeNamed(name: String): PracticeEntity = requireNotNull(practiceNamed(name)) {
        "No practice called '$name' is in the database. Practices present: " +
            database.practiceDao().findAllSnapshot().map { it.name }
    }

    suspend fun occurrencesFor(practiceId: Long): List<ReminderOccurrenceEntity> =
        database.reminderOccurrenceDao().findByPracticeId(practiceId)

    suspend fun entriesFor(practiceId: Long): List<EntryEntity> = database.entryDao().findByPracticeId(practiceId)

    /** The armed occurrence furthest in the future. */
    suspend fun latestArmedOccurrenceFor(practiceId: Long): ReminderOccurrenceEntity {
        val armed = occurrencesFor(practiceId).filter { it.state == STATE_ARMED }
        return requireNotNull(armed.maxByOrNull { it.scheduledAtEpochMs }) {
            "Practice $practiceId has no ARMED reminder occurrence. Occurrences present: " +
                occurrencesFor(practiceId).map { "${it.id}:${it.scheduledDate}:${it.state}" }
        }
    }

    /** Delivers the broadcast that `AlarmManager` sends when the alarm goes off. */
    fun fireArmedAlarmFor(occurrence: ReminderOccurrenceEntity) {
        val intent = Intent(context, ReminderFireReceiver::class.java)
        intent.putExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, occurrence.id)
        context.sendBroadcast(intent)
    }

    /** A posted notification is not visible in `activeNotifications` at once. */
    fun awaitPostedNotification(notificationId: Int): StatusBarNotification {
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        var found = activeNotification(notificationId)
        while (found == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MS)
            found = activeNotification(notificationId)
        }
        return requireNotNull(found) {
            "No notification with id $notificationId appeared within ${POLL_TIMEOUT_MS}ms. " +
                "Notifications currently posted: ${notificationManager.activeNotifications.map { it.id }}. " +
                "areNotificationsEnabled=${notificationManager.areNotificationsEnabled()}"
        }
    }

    /** Its removal is as asynchronous as the post was. */
    fun awaitNotificationCancelled(notificationId: Int) {
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        while (activeNotification(notificationId) != null && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MS)
        }
        require(activeNotification(notificationId) == null) {
            "Notification $notificationId was still posted ${POLL_TIMEOUT_MS}ms after the answer " +
                "was sent; resolving an occurrence must cancel it."
        }
    }

    /** Polls [read] until it returns something; `null` on timeout. */
    fun <T : Any> awaitValue(read: () -> T?): T? {
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        var value = read()
        while (value == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MS)
            value = read()
        }
        return value
    }

    fun assertNoNotificationPosted(notificationId: Int) {
        val deadline = System.currentTimeMillis() + NEGATIVE_POLL_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val found = activeNotification(notificationId)
            require(found == null) {
                "Notification $notificationId was posted, but this practice was deleted before it " +
                    "could fire — deleting a practice must silence its reminder."
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
    }

    fun close() = database.close()

    private fun activeNotification(notificationId: Int): StatusBarNotification? =
        notificationManager.activeNotifications.firstOrNull { it.id == notificationId }
}

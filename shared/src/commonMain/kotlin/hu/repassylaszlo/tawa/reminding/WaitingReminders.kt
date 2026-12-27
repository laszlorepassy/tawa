package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms

/** The reminders that came due during a sitting: they come after it, unless the sitting answered them. */
class WaitingReminders(
    private val store: SittingStore,
    private val reminderOccurrenceDao: ReminderOccurrenceDao,
    private val alarms: ReminderAlarms,
    private val timeProvider: TimeProvider,
) {
    /**
     * Has them fire now, if nothing is running; [hu.repassylaszlo.tawa.scheduling.ReminderFireHandler] decides. One
     * answered meanwhile, deleted, or moved to a later time waits no more.
     */
    suspend fun release() {
        if (store.running.value != null) return
        val now = timeProvider.now().toEpochMilliseconds()
        store.waitingReminders.forEach { id ->
            val occurrence = reminderOccurrenceDao.findById(id)
            if (occurrence?.state == OccurrenceState.ARMED && occurrence.scheduledAtEpochMs <= now) {
                alarms.schedule(id, now)
            } else {
                store.forget(id)
            }
        }
    }
}

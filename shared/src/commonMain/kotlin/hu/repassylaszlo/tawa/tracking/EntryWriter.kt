package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.malaTime
import hu.repassylaszlo.tawa.core.data.dao.nextExtraSlotId
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.toEntity
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import javax.inject.Inject
import kotlinx.datetime.LocalDate

private const val ENTRY_SOURCE_NOTIFICATION = "NOTIFICATION"
private const val ENTRY_SOURCE_IN_APP = "IN_APP"

enum class NotificationEntryStatus(val entryStatus: EntryStatus) {
    COMPLETED(EntryStatus.COMPLETED),
    MISSED(EntryStatus.MISSED),
}

enum class InAppEntryStatus(val entryStatus: EntryStatus) {
    COMPLETED(EntryStatus.COMPLETED),
    MISSED(EntryStatus.MISSED),
    SKIPPED(EntryStatus.SKIPPED),
}

/**
 * What gets written for a slot; [value] is the mala count of a counted practice, [minutes] the length of a
 * sitting that was timed, `null` otherwise.
 */
private data class Answer(
    val status: EntryStatus,
    val source: String,
    val value: Int? = null,
    val minutes: Int? = null,
)

class EntryWriter @Inject constructor(
    private val entryDao: EntryDao,
    private val reminderOccurrenceDao: ReminderOccurrenceDao,
    private val alarms: ReminderAlarms,
    private val notices: ReminderNotices,
    private val timeProvider: TimeProvider,
    private val log: MalaLog,
) {
    /** An answer given on a notification. Does nothing if [occurrenceId] is gone or closed. */
    suspend fun answerOccurrence(occurrenceId: Long, status: NotificationEntryStatus, value: Int? = null) {
        val occ = reminderOccurrenceDao.findById(occurrenceId) ?: return
        resolveOccurrenceAndWrite(occ, Answer(status.entryStatus, ENTRY_SOURCE_NOTIFICATION, value))
    }

    /**
     * An answer given in the app. An open [occurrenceId] is closed with it, like by [resolveOccurrenceAndWrite] for a
     * notification: its alarm and notification go.
     */
    @Suppress("LongParameterList")
    suspend fun answerInApp(
        practiceId: Long,
        date: LocalDate,
        slotId: Long?,
        status: InAppEntryStatus,
        occurrenceId: Long? = null,
        value: Int? = null,
        minutes: Int? = null,
    ) {
        val answer = Answer(status.entryStatus, ENTRY_SOURCE_IN_APP, value, minutes)
        val occ = occurrenceId?.let { reminderOccurrenceDao.findById(it) }
        if (occ != null) {
            resolveOccurrenceAndWrite(occ, answer)
        } else {
            log.noting(practiceId, date) { writeEntry(practiceId, date, slotId, answer) }
        }
    }

    /** Takes an answer back: deletes the entry. */
    suspend fun clearAnswer(practiceId: Long, date: LocalDate, slotId: Long?, occurrenceId: Long? = null) {
        val occ = occurrenceId?.let { reminderOccurrenceDao.findById(it) }
        if (occ != null) {
            reopenOccurrenceAndClear(occ)
        } else {
            log.noting(practiceId, date) { deleteEntry(practiceId, date, slotId) }
        }
    }

    /**
     * Records a sitting that answers no reminder time: beyond the day's slots, or added on its own. Such an entry has a
     * negative slot id, unique within the day, so it counts towards the goal and the totals while every slot keeps its
     * own answer. For malas see `addMalas`.
     */
    suspend fun addExtra(practiceId: Long, date: LocalDate, minutes: Int? = null): Long =
        writeExtra(practiceId, date, Answer(EntryStatus.COMPLETED, ENTRY_SOURCE_IN_APP, minutes = minutes))

    /**
     * Keeps the [minutes] of a sitting stopped early (see `Entry.interrupted`): the goal and every reminder
     * time stay as they were.
     */
    suspend fun addInterrupted(practiceId: Long, date: LocalDate, minutes: Int): Long =
        writeExtra(practiceId, date, Answer(EntryStatus.SKIPPED, ENTRY_SOURCE_IN_APP, minutes = minutes))

    private suspend fun writeExtra(practiceId: Long, date: LocalDate, answer: Answer): Long =
        log.noting(practiceId, date) {
            val slotId = entryDao.nextExtraSlotId(practiceId, date.toString())
            writeEntry(practiceId, date, slotId, answer)
            slotId
        }

    private suspend fun reopenOccurrenceAndClear(occ: ReminderOccurrenceEntity) {
        val slotId = if (occ.slotId == NO_SLOT) null else occ.slotId
        val date = LocalDate.parse(occ.scheduledDate)
        log.noting(occ.practiceId, date) {
            deleteEntry(occ.practiceId, date, slotId)
            reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.FIRED))
        }
    }

    private suspend fun resolveOccurrenceAndWrite(occ: ReminderOccurrenceEntity, answer: Answer) {
        val slotId = if (occ.slotId == NO_SLOT) null else occ.slotId
        val date = LocalDate.parse(occ.scheduledDate)
        log.noting(occ.practiceId, date) {
            writeEntry(occ.practiceId, date, slotId, answer)
            reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.RESOLVED))
        }
        alarms.cancel(occ.id)
        notices.cancel(occ.id)
    }

    private suspend fun writeEntry(practiceId: Long, date: LocalDate, slotId: Long?, answer: Answer) {
        val known = entryDao.findByPracticeAndDate(practiceId, date.toString())
            .find { it.slotId == (slotId ?: NO_SLOT) }
        val knownMinutes = known?.minutes.takeIf {
            known?.status == EntryStatus.COMPLETED.name && answer.status == EntryStatus.COMPLETED
        }
        val entry = Entry(
            practiceId = practiceId,
            date = date,
            slotId = slotId,
            status = answer.status,
            value = answer.value,
            answeredAt = timeProvider.now(),
            minutes = answer.minutes ?: knownMinutes,
        ).toEntity(answer.source)
        if (answer.value != null) {
            entryDao.upsert(entry.copy(answeredAt = malaTime(date), note = known?.note))
        } else {
            val time = known?.minuteOfDay ?: slotId?.let { entryDao.findSlotTime(it) }
            entryDao.upsert(entry.copy(minuteOfDay = time, note = known?.note))
        }
    }

    private suspend fun deleteEntry(practiceId: Long, date: LocalDate, slotId: Long?) {
        entryDao.deleteByPracticeDateSlot(practiceId, date.toString(), slotId ?: NO_SLOT)
    }
}

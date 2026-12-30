package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A practice just done, with the time that its words belong to. */
data class Finished(val practiceName: String, val note: PracticeNote)

/** What has been done today of each active practice, with reminder times or without. */
class PracticesTodayViewModel(
    practiceRepository: PracticeRepository,
    private val entryDao: EntryDao,
    occurrenceDao: ReminderOccurrenceDao,
    private val entryWriter: EntryWriter,
    private val dates: CurrentDateSource,
) : ViewModel() {
    /** By the id of the practice. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val rows: StateFlow<Map<Long, TodayPracticeRow>> = dates.dates().flatMapLatest { today ->
        combine(
            practiceRepository.observeAll(),
            practiceRepository.reminderSlots,
            entryDao.observeDayAndWeek(today),
            occurrenceDao.observeUnresolved(),
        ) { practices, slots, entries, unresolved ->
            val snapshot = TodaySnapshot(entries.day, unresolved, today, entries.week)
            practices.filterNot { it.archived }
                .associate { it.id to buildTodayPracticeRow(it, slots[it.id].orEmpty(), snapshot) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** What was just done, while its words can be added. */
    val finished = MutableStateFlow<Finished?>(null)

    /** The writing of the last "done" of each practice. */
    private val finishing = mutableMapOf<Long, Job>()

    /** Done once more: it answers the first time of the day that waits for it, or counts beyond the times. */
    fun finish(row: TodayPracticeRow) {
        val slot = row.slots.find { it.status == EntryStatus.UNKNOWN }
        // A second tap before the first is written would count twice.
        if ((slot == null && row.settledToday) || finishing[row.practiceId]?.isActive == true) return
        finishing[row.practiceId] = viewModelScope.launch {
            val date = dates.today()
            val slotId = if (slot == null) {
                entryWriter.addExtra(row.practiceId, date)
            } else {
                val done = InAppEntryStatus.COMPLETED
                entryWriter.answerInApp(row.practiceId, date, slot.slotId, done, slot.occurrenceId)
                slot.slotId
            }
            val note = PracticeNote(row.practiceId, date, slotId, slot?.note.orEmpty())
            finished.value = Finished(row.practiceName, note)
        }
    }

    /** Writes what the owner says of the time just done; `null` leaves it without. */
    fun closeFinished(text: String?) {
        val note = finished.value?.note ?: return
        finished.value = null
        if (text == null) return
        viewModelScope.launch {
            val words = text.trim().ifEmpty { null }
            entryDao.setNote(note.practiceId, note.date.toString(), note.slotId ?: NO_SLOT, words)
        }
    }

    /** Takes the last "done" of the day back: first one beyond the reminder times. */
    fun takeBack(row: TodayPracticeRow) {
        viewModelScope.launch {
            val date = dates.today()
            val times = row.slots.map { it.slotId ?: NO_SLOT }.toSet()
            // Extra entries have falling slot ids, so the lowest is the last one.
            val extra = entryDao.findByPracticeAndDate(row.practiceId, date.toString())
                .filter { it.status == EntryStatus.COMPLETED.name && it.slotId !in times }
                .minByOrNull { it.slotId }
            if (extra != null) {
                entryWriter.clearAnswer(row.practiceId, date, extra.slotId)
            } else {
                val slot = row.slots.findLast { it.status == EntryStatus.COMPLETED } ?: return@launch
                entryWriter.clearAnswer(row.practiceId, date, slot.slotId, slot.occurrenceId)
            }
        }
    }
}

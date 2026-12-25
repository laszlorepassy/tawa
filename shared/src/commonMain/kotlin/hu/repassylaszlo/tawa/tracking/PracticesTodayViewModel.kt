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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A practice just done, with the time that its words belong to. */
data class Finished(val practiceName: String, val note: PracticeNote)

/** What has been done today of each active practice, with reminder times or without. */
class PracticesTodayViewModel @Inject constructor(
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
            entryDao.observeByDate(today.toString()),
            occurrenceDao.observeUnresolved(),
        ) { practices, slots, entries, unresolved ->
            val snapshot = TodaySnapshot(entries, unresolved, today)
            practices.filterNot { it.archived }
                .associate { it.id to buildTodayPracticeRow(it, slots[it.id].orEmpty(), snapshot) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** What was just done, while its words can be added. */
    val finished = MutableStateFlow<Finished?>(null)

    /** Done once more: it answers the first time of the day that waits for it. */
    fun finish(row: TodayPracticeRow) {
        val slot = row.slots.find { it.status == EntryStatus.UNKNOWN } ?: return
        viewModelScope.launch {
            val done = InAppEntryStatus.COMPLETED
            val date = dates.today()
            entryWriter.answerInApp(row.practiceId, date, slot.slotId, done, slot.occurrenceId)
            val note = PracticeNote(row.practiceId, date, slot.slotId, slot.note.orEmpty())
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

    /** Takes the last "done" of the day back. */
    fun takeBack(row: TodayPracticeRow) {
        val slot = row.slots.findLast { it.status == EntryStatus.COMPLETED } ?: return
        viewModelScope.launch {
            entryWriter.clearAnswer(row.practiceId, dates.today(), slot.slotId, slot.occurrenceId)
        }
    }
}

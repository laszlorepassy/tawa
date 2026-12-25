@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MINUTE_MS = 60_000L

/** The permission notices as one value: `combine` has typed overloads for five flows only. */
private data class PermissionBanners(
    val canScheduleExactAlarms: Boolean,
    val notificationPermission: NotificationPermissionDecision,
    val now: Instant,
)

@Suppress("LongParameterList")
class TodayViewModel @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val entryDao: EntryDao,
    private val reminderOccurrenceDao: ReminderOccurrenceDao,
    private val entryWriter: EntryWriter,
    private val alarms: ReminderAlarms,
    private val notificationAccess: NotificationAccess,
    private val reminderSettingsStore: ReminderSettingsStore,
    private val currentDateSource: CurrentDateSource,
    private val presetCreator: PresetCreator,
) : ViewModel() {
    private data class TodayDate(val clock: LocalDate, val navigated: LocalDate? = null) {
        val viewed: LocalDate get() = navigated ?: clock
    }

    /** [isPastDay] is `true` when the user has gone back to an earlier day. */
    private data class DateView(val date: LocalDate, val isPastDay: Boolean)

    private val dateState = MutableStateFlow(TodayDate(currentDateSource.today()))

    private val dateView = dateState
        .map { DateView(it.viewed, it.navigated != null) }
        .distinctUntilChanged()

    private val expandedPracticeIds = MutableStateFlow<Set<Long>>(emptySet())

    private val canScheduleExactAlarms = MutableStateFlow(alarms.canScheduleExactAlarms())

    /** Seeded as if never asked before; the refresh in `init` corrects it once the flag is read. */
    private val notificationPermissionDecision =
        MutableStateFlow(notificationAccess.decide(hasRequestedBefore = false))

    /**
     * Sorts the rows into Now and Later, and tells which reminder is next. Read again with every date, so when the
     * clock is set, and by [followTheClock].
     */
    private val nowState = MutableStateFlow(currentDateSource.now())

    private val permissionBanners = combine(
        canScheduleExactAlarms,
        notificationPermissionDecision,
        nowState,
    ) { exactAlarms, notifications, now -> PermissionBanners(exactAlarms, notifications, now) }

    private val dayState = dateView.flatMapLatest { view ->
        combine(
            practiceRepository.observeAll(),
            entryDao.observeByDate(view.date.toString()),
            reminderOccurrenceDao.observeUnresolved(),
            expandedPracticeIds,
            permissionBanners,
        ) { practices, entriesToday, unresolved, expanded, banners ->
            val snapshot = TodaySnapshot(entriesToday, unresolved, view.date)
            val active = practices.filterNot { it.archived }
            val rows = active.map { practice ->
                val slots = practiceRepository.findSlotsFor(practice.id)
                buildTodayPracticeRow(practice, slots, snapshot)
            }
            val sections = groupTodayRows(rows, view.date, currentDateSource.zone(), banners.now)
            TodayUiState(
                rows = rows,
                sections = sections,
                expandedPracticeIds = expanded,
                date = view.date,
                isPastDay = view.isPastDay,
                minuteNow = minuteReached(view.date, banners.now, currentDateSource.zone()),
                offersPresets = active.isEmpty() && !view.isPastDay,
                canScheduleExactAlarms = banners.canScheduleExactAlarms,
                notificationPermission = banners.notificationPermission,
            )
        }
    }

    val uiState: StateFlow<TodayUiState> = combine(dayState, reminderSettingsStore.presetsSkipped) { state, skipped ->
        state.copy(offersPresets = state.offersPresets && !skipped)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        TodayUiState(date = dateState.value.viewed),
    )

    /** Creates the ticked presets. A property, because of detekt's `TooManyFunctions`. */
    val addPresets: (Set<PracticePreset>) -> Unit = { presets ->
        viewModelScope.launch { presetCreator.create(presets) }
    }

    /** Writes what the owner says of an answered time. A property for the same reason. */
    val keepNote: (PracticeNote) -> Unit = { note ->
        viewModelScope.launch {
            entryDao.setNote(note.practiceId, note.date.toString(), note.slotId ?: NO_SLOT, noteOrNull(note.text))
        }
    }

    init {
        refreshNotificationPermission()
        viewModelScope.launch {
            currentDateSource.dates().collect { date ->
                dateState.update { it.copy(clock = date) }
                nowState.value = currentDateSource.now()
            }
        }
    }

    /** Runs while Today is on the screen, and looks at the clock at once and at the start of every minute. */
    suspend fun followTheClock() {
        while (true) {
            val now = currentDateSource.now()
            nowState.value = now
            delay(MINUTE_MS - now.toEpochMilli() % MINUTE_MS)
        }
    }

    fun toggleExpanded(practiceId: Long) = expandedPracticeIds.update {
        if (practiceId in it) it - practiceId else it + practiceId
    }

    fun answer(practiceId: Long, slot: TodaySlot, status: InAppEntryStatus) {
        val date = uiState.value.date
        viewModelScope.launch {
            val done = slot.takeIf { status == InAppEntryStatus.COMPLETED }
            entryWriter.answerInApp(
                practiceId, date, slot.slotId, status, slot.occurrenceId, done?.value, done?.minutes,
            )
            // The malas and the words about them are given together.
            if (done?.value != null) keepNote(PracticeNote(practiceId, date, slot.slotId, slot.note.orEmpty()))
        }
    }

    /** Takes an answer back, on the day that is shown. */
    fun clearAnswer(practiceId: Long, slot: TodaySlot) {
        val date = uiState.value.date
        viewModelScope.launch {
            entryWriter.clearAnswer(practiceId, date, slot.slotId, slot.occurrenceId)
        }
    }

    fun showPreviousDay() {
        val previous = dateState.value.viewed.minusDays(1)
        expandedPracticeIds.value = emptySet()
        dateState.update { it.copy(navigated = previous) }
    }

    fun showNextDay() {
        val current = dateState.value
        val next = current.viewed.plusDays(1)
        if (next >= current.clock) {
            if (current.navigated != null) {
                expandedPracticeIds.value = emptySet()
                dateState.update { it.copy(navigated = null) }
            }
        } else {
            expandedPracticeIds.value = emptySet()
            dateState.update { it.copy(navigated = next) }
        }
    }

    fun showToday() {
        if (dateState.value.navigated != null) {
            expandedPracticeIds.value = emptySet()
            dateState.update { it.copy(navigated = null) }
        }
    }

    /** Called on `ON_RESUME`: the user may be coming back from the system's settings. */
    fun refreshExactAlarmPermission() {
        canScheduleExactAlarms.value = alarms.canScheduleExactAlarms()
    }

    /** Called on `ON_RESUME`, like [refreshExactAlarmPermission]. */
    fun refreshNotificationPermission() {
        viewModelScope.launch {
            notificationPermissionDecision.value =
                notificationAccess.decide(reminderSettingsStore.hasRequestedNotificationPermission())
        }
    }

    /** Called after the permission dialog, whatever the answer was: the flag means "we have asked". */
    fun recordNotificationPermissionRequested() {
        viewModelScope.launch {
            reminderSettingsStore.recordRequestedNotificationPermission()
            notificationPermissionDecision.value =
                notificationAccess.decide(reminderSettingsStore.hasRequestedNotificationPermission())
        }
    }
}

private fun noteOrNull(typed: String): String? = typed.trim().ifEmpty { null }

/** The Unix epoch, spelled out: `LocalDate.EPOCH` is API 34 and minSdk is 31 (lint `NewApi`). */
private val PLACEHOLDER_DATE: LocalDate = LocalDate.ofEpochDay(0)

data class TodayUiState(
    val rows: List<TodayPracticeRow> = emptyList(),
    val sections: List<TodaySection> = emptyList(),
    val expandedPracticeIds: Set<Long> = emptySet(),
    val date: LocalDate = PLACEHOLDER_DATE,
    val isPastDay: Boolean = false,
    /** See [minuteReached]. */
    val minuteNow: Int = 0,
    /**
     * There is no active practice at all and the presets were not skipped, so an empty Today
     * offers them. `false` until the first
     * emission has said so, or the offer would flash on every start.
     */
    val offersPresets: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    /** The default shows no notice. */
    val notificationPermission: NotificationPermissionDecision = NotificationPermissionDecision.GRANTED,
)

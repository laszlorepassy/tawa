package hu.repassylaszlo.tawa.tracking

import app.cash.turbine.test
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

private val TODAY: LocalDate = LocalDate.parse("2026-09-01")
private val TOMORROW: LocalDate = TODAY.plusDays(1)
private val YESTERDAY: LocalDate = TODAY.minusDays(1)
private val TWO_DAYS_AGO: LocalDate = TODAY.minusDays(2)
private val THREE_DAYS_AGO: LocalDate = TODAY.minusDays(3)
private val FIXED_INSTANT: Instant = Instant.parse("2026-09-01T08:00:00Z")
private val ZONE: ZoneId = ZoneId.of("UTC")
private const val PRACTICE_ID = 7L
private const val PRACTICE_COLOR_ARGB = 0xFF009688.toInt()
private const val MORNING_SLOT_ID = 1L
private const val EVENING_SLOT_ID = 2L
private const val OCCURRENCE_ID = 11L
private const val MORNING_MINUTE = 8 * 60
private const val EVENING_MINUTE = 20 * 60
private const val STATE_ARMED = "ARMED"

private fun practice(id: Long = PRACTICE_ID, name: String = "Read", colorArgb: Int = PRACTICE_COLOR_ARGB) = Practice(
    id = id, name = name, colorArgb = colorArgb, notes = null,
    archived = false, archivedAt = null, createdAt = FIXED_INSTANT, dailyGoal = 2,
)

private fun slot(id: Long, minuteOfDay: Int) =
    ReminderSlot(id = id, practiceId = PRACTICE_ID, minuteOfDay = minuteOfDay, enabled = true)

private fun entryEntity(slotId: Long, status: EntryStatus, date: LocalDate = TODAY) = EntryEntity(
    practiceId = PRACTICE_ID, date = date.toString(), slotId = slotId, status = status.name,
    value = null, answeredAt = FIXED_INSTANT.toString(), source = "IN_APP",
)

private fun occurrence(
    id: Long,
    slotId: Long,
    state: String,
    scheduledDate: LocalDate = TODAY,
) = ReminderOccurrenceEntity(
    id = id, practiceId = PRACTICE_ID, slotId = slotId, scheduledDate = scheduledDate.toString(), scheduledAtEpochMs = 0,
    state = state, notifiedAtEpochMs = null,
    resolveDeadlineMs = 0,
)

private class FakeCurrentDateSource(
    initial: LocalDate,
    private val zone: ZoneId = ZONE,
    var instant: Instant = FIXED_INSTANT,
) : CurrentDateSource {
    val emissions = MutableStateFlow(initial)
    var current: LocalDate = initial

    override fun dates(): Flow<LocalDate> = emissions
    override fun refresh() {
        emissions.value = current
    }

    override fun today(): LocalDate = current
    override fun zone(): ZoneId = zone
    override fun now(): Instant = instant

    /** As when the midnight timer fires with the screen open; [current] alone stands for a sleeping phone. */
    fun advanceTo(date: LocalDate) {
        current = date
        emissions.value = date
    }
}

private fun entryDaoStub(entriesByDate: Map<LocalDate, List<EntryEntity>> = mapOf(TODAY to emptyList())): EntryDao {
    val flowsByDate = entriesByDate.mapKeys { (date, _) -> date.toString() }
        .mapValues { (_, entries) -> MutableStateFlow(entries) }
    return mockk {
        every { observeByDate(any()) } answers {
            val date = firstArg<String>()
            flowsByDate[date] ?: error(
                "TodayViewModelTest.entryDaoStub: no fixture registered for date '$date' — " +
                    "add it to buildViewModel()'s entriesByDate map.",
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the rollup collapses a mixed multi-slot day while each slot keeps its own status`() {
        val snapshot = TodaySnapshot(
            entriesToday = listOf(entryEntity(MORNING_SLOT_ID, EntryStatus.COMPLETED)),
            unresolvedOccurrences = listOf(occurrence(OCCURRENCE_ID, EVENING_SLOT_ID, STATE_ARMED)),
            today = TODAY,
        )

        val row = requireNotNull(buildTodayPracticeRow(practice(), twoSlots(), snapshot))

        assertEquals(DayStatus.PARTIAL, row.dayStatus)
        assertEquals(listOf(EntryStatus.COMPLETED, EntryStatus.UNKNOWN), row.slots.map { it.status })
        assertEquals(listOf(null, OCCURRENCE_ID), row.slots.map { it.occurrenceId })
        assertEquals(PRACTICE_COLOR_ARGB, row.colorArgb)
    }

    @Test
    fun `a slot never adopts another day's occurrence, even when today's has resolved away`() {
        val snapshot = TodaySnapshot(
            entriesToday = emptyList(),
            unresolvedOccurrences = listOf(
                occurrence(OCCURRENCE_ID, MORNING_SLOT_ID, STATE_ARMED, scheduledDate = TODAY.plusDays(1)),
                occurrence(OCCURRENCE_ID + 1, EVENING_SLOT_ID, STATE_ARMED, scheduledDate = TODAY.plusDays(2)),
            ),
            today = TODAY,
        )

        val row = requireNotNull(buildTodayPracticeRow(practice(), twoSlots(), snapshot))

        assertEquals(
            listOf(null, null),
            row.slots.map { it.occurrenceId },
            "no slot may carry an occurrence handle from another day",
        )
    }

    @Test
    fun `toggling a practice row expands it and toggling again collapses it`() = runTest {
        val viewModel = buildViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertEquals(listOf("Read"), initial.rows.map { it.practiceName })
            assertTrue(initial.expandedPracticeIds.isEmpty())

            viewModel.toggleExpanded(PRACTICE_ID)
            assertEquals(setOf(PRACTICE_ID), awaitItem().expandedPracticeIds)

            viewModel.toggleExpanded(PRACTICE_ID)
            assertTrue(awaitItem().expandedPracticeIds.isEmpty())
        }
    }

    @Test
    fun `answering hands EntryWriter the slot's live occurrence handle and the injected today`() = runTest {
        val entryWriter = mockk<EntryWriter>(relaxUnitFun = true)
        val viewModel = buildViewModel(entryWriter)

        val slot = viewModel.uiState.first { it.rows.isNotEmpty() }.rows.single().slots.first()
        viewModel.answer(PRACTICE_ID, slot, InAppEntryStatus.SKIPPED)

        coVerify(exactly = 1) {
            entryWriter.answerInApp(PRACTICE_ID, TODAY, MORNING_SLOT_ID, InAppEntryStatus.SKIPPED, OCCURRENCE_ID)
        }
    }

    @Test
    fun `crossing midnight while displayed re-subscribes EntryDao and moves the rollup and the occurrence filter`() =
        runTest {
            val currentDateSource = FakeCurrentDateSource(TODAY)
            val viewModel = buildViewModel(
                currentDateSource = currentDateSource,
                entriesByDate = mapOf(
                    TODAY to listOf(entryEntity(MORNING_SLOT_ID, EntryStatus.COMPLETED, TODAY)),
                    TOMORROW to emptyList(),
                ),
                unresolvedOccurrences = listOf(
                    occurrence(OCCURRENCE_ID, MORNING_SLOT_ID, STATE_ARMED, scheduledDate = TODAY),
                    occurrence(OCCURRENCE_ID + 1, EVENING_SLOT_ID, STATE_ARMED, scheduledDate = TOMORROW),
                ),
            )

            viewModel.uiState.test {
                val onTodayState = awaitItem()
                val onToday = onTodayState.rows.single()
                assertEquals(DayStatus.PARTIAL, onToday.dayStatus)
                assertEquals(listOf(EntryStatus.COMPLETED, EntryStatus.UNKNOWN), onToday.slots.map { it.status })
                assertEquals(listOf(OCCURRENCE_ID, null), onToday.slots.map { it.occurrenceId })

                viewModel.toggleExpanded(PRACTICE_ID)
                val expandedState = awaitItem()
                assertEquals(setOf(PRACTICE_ID), expandedState.expandedPracticeIds)

                currentDateSource.advanceTo(TOMORROW)

                val onTomorrow = awaitItem()
                assertEquals(DayStatus.PENDING, onTomorrow.rows.single().dayStatus)
                assertEquals(
                    listOf(EntryStatus.UNKNOWN, EntryStatus.UNKNOWN),
                    onTomorrow.rows.single().slots.map { it.status },
                )
                assertEquals(listOf(null, OCCURRENCE_ID + 1), onTomorrow.rows.single().slots.map { it.occurrenceId })
                assertEquals(
                    setOf(PRACTICE_ID),
                    onTomorrow.expandedPracticeIds,
                    "a live-edge midnight rollover must leave expandedPracticeIds alone",
                )
            }
        }

    @Test
    fun `answer writes against the currently displayed date, even for a slot captured before midnight rolled over`() =
        runTest {
            val entryWriter = mockk<EntryWriter>(relaxUnitFun = true)
            val currentDateSource = FakeCurrentDateSource(TODAY)
            val viewModel = buildViewModel(
                entryWriter = entryWriter,
                currentDateSource = currentDateSource,
                entriesByDate = mapOf(TODAY to emptyList(), TOMORROW to emptyList()),
            )
            val slotFromBeforeMidnight = viewModel.uiState.first { it.rows.isNotEmpty() }.rows.single().slots.first()

            currentDateSource.advanceTo(TOMORROW)
            assertEquals(TOMORROW, viewModel.uiState.value.date)

            viewModel.answer(PRACTICE_ID, slotFromBeforeMidnight, InAppEntryStatus.COMPLETED)

            coVerify(exactly = 1) {
                entryWriter.answerInApp(
                    PRACTICE_ID,
                    TOMORROW,
                    slotFromBeforeMidnight.slotId,
                    InAppEntryStatus.COMPLETED,
                    slotFromBeforeMidnight.occurrenceId,
                )
            }
            coVerify(exactly = 0) { entryWriter.answerInApp(PRACTICE_ID, TODAY, any(), any(), any()) }
        }

    @Test
    fun `a refresh of the date source corrects a stale day left over from backgrounding`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), TOMORROW to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }
        assertEquals(TODAY, viewModel.uiState.value.date)

        currentDateSource.current = TOMORROW

        currentDateSource.refresh()

        assertEquals(TOMORROW, viewModel.uiState.value.date)
    }

    @Test
    fun `the banner state mirrors canScheduleExactAlarms, both when denied and when granted`() = runTest {
        val deniedViewModel = buildViewModel(
            alarmScheduler = mockk { every { canScheduleExactAlarms() } returns false },
        )
        assertTrue(deniedViewModel.uiState.first().canScheduleExactAlarms.not())

        val grantedViewModel = buildViewModel(
            alarmScheduler = mockk { every { canScheduleExactAlarms() } returns true },
        )
        assertTrue(grantedViewModel.uiState.first().canScheduleExactAlarms)
    }

    @Test
    fun `refreshExactAlarmPermission re-reads a permission granted after construction`() = runTest {
        val alarmScheduler = mockk<AlarmScheduler> {
            every { canScheduleExactAlarms() } returns false andThen true
        }
        val viewModel = buildViewModel(alarmScheduler = alarmScheduler)
        assertTrue(viewModel.uiState.first().canScheduleExactAlarms.not())

        viewModel.refreshExactAlarmPermission()

        assertTrue(viewModel.uiState.first().canScheduleExactAlarms)
    }

    @Test
    fun `the notification permission decision surfaces into the ui state`() = runTest {
        val requesting = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.SHOULD_REQUEST
            },
        )
        assertEquals(NotificationPermissionDecision.SHOULD_REQUEST, requesting.uiState.first().notificationPermission)

        val granted = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.GRANTED
            },
        )
        assertEquals(NotificationPermissionDecision.GRANTED, granted.uiState.first().notificationPermission)
    }

    /** `BLOCKED` can only be undone in the system settings, so it is read again on return. */
    @Test
    fun `refreshNotificationPermission picks up a permission granted while the screen was paused`() = runTest {
        var grantedInSystemSettings = false
        val notificationPermission = mockk<NotificationAccess> {
            every { decide(any()) } answers {
                if (grantedInSystemSettings) {
                    NotificationPermissionDecision.GRANTED
                } else {
                    NotificationPermissionDecision.BLOCKED
                }
            }
        }
        val viewModel = buildViewModel(notificationPermission = notificationPermission)
        assertEquals(NotificationPermissionDecision.BLOCKED, viewModel.uiState.first().notificationPermission)

        grantedInSystemSettings = true
        viewModel.refreshNotificationPermission()

        assertEquals(NotificationPermissionDecision.GRANTED, viewModel.uiState.first().notificationPermission)
    }

    /** "Asked" turns the next decision from `SHOULD_REQUEST` into `BLOCKED`. */
    @Test
    fun `recordNotificationPermissionRequested writes the flag and moves SHOULD_REQUEST to BLOCKED`() = runTest {
        var alreadyAsked = false
        val reminderSettingsStore = mockk<ReminderSettingsStore> {
            coEvery { hasRequestedNotificationPermission() } answers { alreadyAsked }
            coEvery { recordRequestedNotificationPermission() } answers { alreadyAsked = true }
            every { presetsSkipped } returns flowOf(false)
        }
        val notificationPermission = mockk<NotificationAccess> {
            every { decide(any()) } answers {
                if (firstArg<Boolean>()) {
                    NotificationPermissionDecision.BLOCKED
                } else {
                    NotificationPermissionDecision.SHOULD_REQUEST
                }
            }
        }
        val viewModel = buildViewModel(
            notificationPermission = notificationPermission,
            reminderSettingsStore = reminderSettingsStore,
        )
        assertEquals(NotificationPermissionDecision.SHOULD_REQUEST, viewModel.uiState.first().notificationPermission)

        viewModel.recordNotificationPermissionRequested()

        coVerify(exactly = 1) { reminderSettingsStore.recordRequestedNotificationPermission() }
        assertEquals(NotificationPermissionDecision.BLOCKED, viewModel.uiState.first().notificationPermission)
    }

    @Test
    fun `a midnight tick while on a past day does not move uiState's date`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList(), TOMORROW to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        viewModel.uiState.first { it.date == YESTERDAY }

        currentDateSource.advanceTo(TOMORROW)

        assertEquals(YESTERDAY, viewModel.uiState.value.date)
    }

    @Test
    fun `a refresh while on a past day does not move it`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList(), TOMORROW to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        viewModel.uiState.first { it.date == YESTERDAY }

        currentDateSource.current = TOMORROW
        currentDateSource.refresh()

        assertEquals(YESTERDAY, viewModel.uiState.value.date)
    }

    @Test
    fun `showToday after a tick that fired while away lands on the new clock date`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList(), TOMORROW to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        viewModel.uiState.first { it.date == YESTERDAY }

        currentDateSource.advanceTo(TOMORROW)
        viewModel.showToday()

        assertEquals(TOMORROW, viewModel.uiState.value.date)
    }

    @Test
    fun `forward navigation onto today re-attaches, so a later tick still moves the view`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList(), TOMORROW to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        viewModel.uiState.first { it.date == YESTERDAY }
        viewModel.showNextDay()
        assertEquals(TODAY, viewModel.uiState.first { it.date == TODAY }.date)

        currentDateSource.advanceTo(TOMORROW)

        assertEquals(TOMORROW, viewModel.uiState.value.date)
    }

    @Test
    fun `showNextDay at the live edge is a no-op`() = runTest {
        val viewModel = buildViewModel(entriesByDate = mapOf(TODAY to emptyList()))
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showNextDay()

        assertEquals(TODAY, viewModel.uiState.value.date)
        assertTrue(viewModel.uiState.value.isPastDay.not())
    }

    @Test
    fun `N backward steps reach clock minus N, unbounded`() = runTest {
        val viewModel = buildViewModel(
            entriesByDate = mapOf(
                TODAY to emptyList(),
                YESTERDAY to emptyList(),
                TWO_DAYS_AGO to emptyList(),
                THREE_DAYS_AGO to emptyList(),
            ),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        repeat(3) { viewModel.showPreviousDay() }

        assertEquals(THREE_DAYS_AGO, viewModel.uiState.first { it.date == THREE_DAYS_AGO }.date)
    }

    @Test
    fun `answer on a past day passes the viewed date to answerInApp`() = runTest {
        val entryWriter = mockk<EntryWriter>(relaxUnitFun = true)
        val viewModel = buildViewModel(
            entryWriter = entryWriter,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        val slot = viewModel.uiState.first { it.date == YESTERDAY }.rows.single().slots.first()
        viewModel.answer(PRACTICE_ID, slot, InAppEntryStatus.COMPLETED)

        coVerify(exactly = 1) {
            entryWriter.answerInApp(PRACTICE_ID, YESTERDAY, slot.slotId, InAppEntryStatus.COMPLETED, slot.occurrenceId)
        }
    }

    @Test
    fun `both expansion sets are empty after a navigation that changes the viewed date`() = runTest {
        val viewModel = buildViewModel(entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()))
        viewModel.uiState.first { it.rows.isNotEmpty() }
        viewModel.toggleExpanded(PRACTICE_ID)
        viewModel.uiState.first { it.expandedPracticeIds.isNotEmpty() }

        viewModel.showPreviousDay()

        val onYesterday = viewModel.uiState.first { it.date == YESTERDAY }
        assertTrue(onYesterday.expandedPracticeIds.isEmpty())
    }

    @Test
    fun `a tick while navigated away neither clears expansion state nor re-subscribes Room`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY)
        val entryDao = entryDaoStub(mapOf(TODAY to emptyList(), YESTERDAY to emptyList(), TOMORROW to emptyList()))
        val viewModel = buildViewModel(currentDateSource = currentDateSource, entryDao = entryDao)
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        viewModel.toggleExpanded(PRACTICE_ID)
        viewModel.uiState.first { it.date == YESTERDAY && it.expandedPracticeIds.isNotEmpty() }

        currentDateSource.advanceTo(TOMORROW)

        val stillOnYesterday = viewModel.uiState.value
        assertEquals(YESTERDAY, stillOnYesterday.date)
        assertEquals(setOf(PRACTICE_ID), stillOnYesterday.expandedPracticeIds)
        verify(exactly = 1) { entryDao.observeByDate(YESTERDAY.toString()) }
    }

    @Test
    fun `the time moves on while Today is on the screen, and all of a past day is over`() = runTest {
        val currentDateSource = FakeCurrentDateSource(TODAY, instant = Instant.parse("2026-09-01T19:59:30Z"))
        val viewModel = buildViewModel(
            currentDateSource = currentDateSource,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()),
        )
        fun next() = viewModel.uiState.value.let { reminderProgress(it.rows.single(), it.minuteNow).nextMinuteOfDay }
        val clock = launch { viewModel.followTheClock() }
        runCurrent()
        assertEquals(EVENING_MINUTE, next())

        currentDateSource.instant = Instant.parse("2026-09-01T20:01:00Z")
        advanceTimeBy(29_000)
        assertEquals(EVENING_MINUTE, next())
        advanceTimeBy(2_000)
        assertNull(next())

        currentDateSource.instant = Instant.parse("2026-09-01T07:00:00Z")
        advanceTimeBy(60_000)
        assertEquals(MORNING_MINUTE, next())
        viewModel.showPreviousDay()
        assertNull(next())
        clock.cancel()
    }

    @Test
    fun `isPastDay is true off the live edge, false at it`() = runTest {
        val viewModel = buildViewModel(entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()))
        assertTrue(viewModel.uiState.first { it.rows.isNotEmpty() }.isPastDay.not())

        viewModel.showPreviousDay()
        assertTrue(viewModel.uiState.first { it.date == YESTERDAY }.isPastDay)

        viewModel.showToday()
        assertTrue(viewModel.uiState.first { it.date == TODAY }.isPastDay.not())
    }

    @Test
    fun `a past occurrence absent from observeUnresolved builds a slot with a null occurrenceId`() = runTest {
        val viewModel = buildViewModel(
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()),
            unresolvedOccurrences = listOf(
                occurrence(OCCURRENCE_ID, MORNING_SLOT_ID, STATE_ARMED, scheduledDate = TODAY),
            ),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        val slot = viewModel.uiState.first { it.date == YESTERDAY }.rows.single().slots.first()

        assertNull(slot.occurrenceId)
    }

    @Test
    fun `a past slot is freely re-editable through every status, twice around the cycle`() = runTest {
        val entryWriter = mockk<EntryWriter>(relaxUnitFun = true)
        val viewModel = buildViewModel(
            entryWriter = entryWriter,
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()),
        )
        viewModel.uiState.first { it.rows.isNotEmpty() }

        viewModel.showPreviousDay()
        val slot = viewModel.uiState.first { it.date == YESTERDAY }.rows.single().slots.first()

        val cycle = listOf(InAppEntryStatus.COMPLETED, InAppEntryStatus.MISSED, InAppEntryStatus.SKIPPED)
        repeat(2) {
            cycle.forEach { status -> viewModel.answer(PRACTICE_ID, slot, status) }
        }

        cycle.forEach { status ->
            coVerify(exactly = 2) {
                entryWriter.answerInApp(PRACTICE_ID, YESTERDAY, slot.slotId, status, slot.occurrenceId)
            }
        }
    }

    private fun twoSlots() = listOf(slot(MORNING_SLOT_ID, MORNING_MINUTE), slot(EVENING_SLOT_ID, EVENING_MINUTE))

    @Test
    fun `the presets are offered only today and only while no practice is active`() = runTest {
        assertTrue(buildViewModel(practices = emptyList()).uiState.value.offersPresets)
        assertTrue(buildViewModel(practices = listOf(practice().copy(archived = true))).uiState.value.offersPresets)
        assertEquals(false, buildViewModel().uiState.value.offersPresets)

        val onAPastDay = buildViewModel(
            practices = emptyList(),
            entriesByDate = mapOf(TODAY to emptyList(), YESTERDAY to emptyList()),
        )
        onAPastDay.showPreviousDay()
        assertEquals(false, onAPastDay.uiState.value.offersPresets)
    }

    @Test
    fun `the presets skipped on the first page are not offered again`() = runTest {
        val skipped = mockk<ReminderSettingsStore> {
            coEvery { hasRequestedNotificationPermission() } returns false
            every { presetsSkipped } returns flowOf(true)
        }
        val viewModel = buildViewModel(practices = emptyList(), reminderSettingsStore = skipped)
        assertEquals(false, viewModel.uiState.value.offersPresets)
    }

    @Test
    fun `the presets confirmed on an empty Today are created`() = runTest {
        val presetCreator = mockk<PresetCreator>(relaxUnitFun = true)
        val ticked = setOf(PracticePreset.TAWA, PracticePreset.OTHER_MANTRA)

        buildViewModel(practices = emptyList(), presetCreator = presetCreator).addPresets(ticked)

        coVerify(exactly = 1) { presetCreator.create(ticked) }
    }

    @Suppress("LongParameterList")
    private fun buildViewModel(
        entryWriter: EntryWriter = mockk(relaxUnitFun = true),
        alarmScheduler: AlarmScheduler = mockk {
            every { canScheduleExactAlarms() } returns true
        },
        notificationPermission: NotificationAccess = mockk {
            every { decide(any()) } returns NotificationPermissionDecision.GRANTED
        },
        reminderSettingsStore: ReminderSettingsStore = mockk(relaxUnitFun = true) {
            coEvery { hasRequestedNotificationPermission() } returns false
            every { presetsSkipped } returns flowOf(false)
        },
        currentDateSource: FakeCurrentDateSource = FakeCurrentDateSource(TODAY),
        entriesByDate: Map<LocalDate, List<EntryEntity>> = mapOf(TODAY to emptyList()),
        unresolvedOccurrences: List<ReminderOccurrenceEntity> =
            listOf(occurrence(OCCURRENCE_ID, MORNING_SLOT_ID, STATE_ARMED)),
        entryDao: EntryDao = entryDaoStub(entriesByDate),
        practices: List<Practice> = listOf(practice()),
        presetCreator: PresetCreator = mockk(relaxUnitFun = true),
    ): TodayViewModel {
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns MutableStateFlow(practices)
            coEvery { findSlotsFor(PRACTICE_ID) } returns twoSlots()
        }
        val occurrenceDao = mockk<ReminderOccurrenceDao> {
            every { observeUnresolved() } returns MutableStateFlow(unresolvedOccurrences)
        }
        return TodayViewModel(
            practiceRepository, entryDao, occurrenceDao, entryWriter, alarmScheduler,
            notificationPermission, reminderSettingsStore, currentDateSource,
            presetCreator,
        )
    }
}

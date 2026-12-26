package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.ui.AndroidTextSource
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import hu.repassylaszlo.tawa.tracking.entryWriter
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Where a finished sitting ends up, over a real database and the real on-disk [SittingStore]. */
@RunWith(AndroidJUnit4::class)
class SittingRecorderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var store: SittingStore
    private lateinit var recorder: SittingRecorder

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
        store = SittingStore(SittingPreferences(context))
        clearStore()
        recorder = SittingRecorder(
            store, fixture.practiceRepository, fixture.database.entryDao(),
            fixture.database.reminderOccurrenceDao(), fixture.entryWriter(),
            WaitingReminders(store, fixture.database.reminderOccurrenceDao(), mockk(relaxed = true), fixture.timeProvider),
            OpenPractice(store, fixture.practiceRepository, fixture.database, AndroidTextSource(context)),
        )
    }

    @After
    fun tearDown() {
        clearStore()
        fixture.close()
    }

    private fun clearStore() {
        store.setRunning(null)
        store.setUnassigned(emptyList())
        store.setInterrupted(null)
    }

    private fun finished(startMinute: Int = NOON, slot: SittingSlot? = null) = Sitting(
        endAt = SystemClock.elapsedRealtime() - 1,
        boot = store.boot,
        minutes = 5,
        date = fixture.timeProvider.today().toString(),
        startMinute = startMinute,
        slot = slot,
    )

    private suspend fun entries(practiceId: Long): List<EntryEntity> =
        fixture.database.entryDao().findByPracticeAndDate(practiceId, fixture.timeProvider.today().toString())

    private suspend fun tawa(): Long {
        fixture.presetCreator.create(PracticePreset.TAWA)
        return fixture.practiceRepository.observeAll().first().single().id
    }

    private suspend fun settle(sitting: Sitting) {
        store.setRunning(sitting)
        recorder.settle()
    }

    @Test
    fun aSittingStartedFromATimeAnswersThatTimeOnceHoweverManySeeItsEnd() = runBlocking {
        val practiceId = tawa()
        val evening = fixture.practiceRepository.findSlotsFor(practiceId).single { it.minuteOfDay == 1320 }
        store.setRunning(finished(slot = SittingSlot(practiceId, evening.id)))

        List(3) { async { recorder.settle() } }.awaitAll()

        assertEquals(
            listOf(Triple(evening.id, "COMPLETED", 5)),
            entries(practiceId).map { Triple(it.slotId, it.status, it.minutes) },
        )
        assertNull(store.running.value)
        assertEquals("Gompa", recorder.outcome.value?.name)
    }

    @Test
    fun aFreeSittingAnswersTheNearestOpenTimeAndIsAnExtraOneOnceNoneIsLeft() = runBlocking {
        val practiceId = tawa()
        val slots = fixture.practiceRepository.findSlotsFor(practiceId).filter { it.enabled }
        val nearest = slots.minBy { abs(it.minuteOfDay - NOON) }

        settle(finished())
        assertEquals(listOf(nearest.id), entries(practiceId).map { it.slotId })

        repeat(slots.size) { settle(finished()) }
        val recorded = entries(practiceId)
        assertEquals(slots.map { it.id }.toSet() + -1L, recorded.map { it.slotId }.toSet())
        assertEquals(slots.size + 1, recorded.size)
        assertEquals(setOf<Int?>(5), recorded.map { it.minutes }.toSet())
    }

    @Test
    fun withSeveralTimedPracticesTheSittingWaitsForTheAnswer() = runBlocking {
        val tawa = tawa()
        val other = fixture.seedPracticeWithEnabledSlot(name = "Stretch").practiceId
        settle(finished())
        assertTrue(entries(tawa).isEmpty() && entries(other).isEmpty())
        // On disk, so the question survives the process.
        assertEquals(1, SittingStore(SittingPreferences(context)).unassigned.value.size)

        // A second one does not take the first one's place.
        settle(finished().copy(minutes = 7))
        recorder.assign(other)
        assertEquals(listOf<Int?>(5), entries(other).map { it.minutes })
        assertEquals(listOf(7), store.unassigned.value.map { it.minutes })

        recorder.assign(null)
        assertEquals(0, entries(tawa).size)
        assertEquals(1, entries(other).size)
        assertTrue(store.unassigned.value.isEmpty())
    }

    /** Begun by an older version, whose sittings without a practice had one of their own. */
    @Test
    fun anOpenSittingGoesToThePracticeOfItsNameOrWaits() = runBlocking {
        val open = finished().copy(isOpen = true)
        store.setRunning(open)
        // On disk, as the process may end before the sitting does.
        assertEquals(true, SittingStore(SittingPreferences(context)).running.value?.isOpen)
        recorder.settle()
        assertEquals(1, store.unassigned.value.size)
        store.setUnassigned(emptyList())

        val practice = PracticePreset.TAWA.practice.toPractice(context.getString(R.string.timer_open_practice), Instant.fromEpochSeconds(0))
        val id = fixture.practiceRepository.create(practice)
        settle(open.copy(minutes = 7))
        assertEquals(listOf<Int?>(7), entries(id).map { it.minutes })
        assertTrue(store.unassigned.value.isEmpty())
    }

    @Test
    fun aSittingWithoutItsPracticeWaitsUntilThereIsOne() = runBlocking {
        settle(finished())
        settle(finished(slot = SittingSlot(practiceId = 999, slotId = 1)).copy(name = "Deleted"))
        assertEquals(2, store.unassigned.value.size)

        val practiceId = tawa()
        repeat(2) { recorder.assign(practiceId) }

        assertEquals(2, entries(practiceId).size)
        assertTrue(store.unassigned.value.isEmpty())
    }

    @Test
    fun aSittingThatIsRunningOrAlreadyRecordedAnswersNothing() = runBlocking {
        val practiceId = tawa()
        val reminder = fixture.practiceRepository.findSlotsFor(practiceId).first()
        settle(finished(slot = SittingSlot(practiceId, reminder.id)).copy(recorded = true))
        val running = finished().copy(endAt = SystemClock.elapsedRealtime() + 60_000)
        settle(running)

        assertEquals(running, store.running.value)
        assertTrue(entries(practiceId).isEmpty())
    }

    /** The "Yes, start" of a notification writes the answer first. */
    @Test
    fun aSittingRecordedAtItsStartOnlyAddsItsLengthToThatAnswer() = runBlocking {
        val practiceId = tawa()
        val (first, second) = fixture.practiceRepository.findSlotsFor(practiceId)
        val today = fixture.timeProvider.today()
        fixture.entryWriter().answerInApp(practiceId, today, first.id, InAppEntryStatus.COMPLETED)
        fixture.entryWriter().answerInApp(practiceId, today, second.id, InAppEntryStatus.MISSED)

        settle(finished(slot = SittingSlot(practiceId, first.id)).copy(recorded = true))
        val outcome = checkNotNull(recorder.outcome.value)
        assertEquals(first.id to 5, outcome.slotId to outcome.minutes)
        recorder.keepNote(outcome, " Calm ")
        withTimeout(WAIT_MILLIS) { recorder.outcome.first { it?.note == "Calm" } }
        assertEquals("Calm", entries(practiceId).single { it.slotId == first.id }.note)
        settle(finished(slot = SittingSlot(practiceId, second.id)).copy(recorded = true))

        assertEquals(
            setOf(Triple(first.id, "COMPLETED", 5), Triple(second.id, "MISSED", null)),
            entries(practiceId).map { Triple(it.slotId, it.status, it.minutes) }.toSet(),
        )
    }

    @Test
    fun aRunningSittingOutlivesTheProcessButNotAReboot() {
        val running = finished().copy(endAt = SystemClock.elapsedRealtime() + 60_000)
        store.setRunning(running)
        assertEquals(running, SittingStore(SittingPreferences(context)).running.value)

        store.setRunning(running.copy(boot = store.boot - 1))
        assertNull(SittingStore(SittingPreferences(context)).running.value)
    }

    /** The clock of the end restarts with the phone, so the time since then says nothing after that. */
    @Test
    fun aSittingEndedBeforeARebootHasNoOvertime() = runBlocking {
        tawa()
        val over = finished()
        store.setInterrupted(over.copy(boot = store.boot - 1))
        recorder.settle()
        assertEquals(5, recorder.outcome.value?.minutes)
        assertNull(recorder.outcome.value?.overtimeSince)

        store.setInterrupted(over)
        recorder.settle()
        assertEquals(over.endAt, recorder.outcome.value?.overtimeSince)
    }

    @Test
    fun stoppingAnOlderSittingLeavesTheNewerOneRunning() = runBlocking {
        val timer = timer()
        val older = timer.start(SittingPlan(5))
        SystemClock.sleep(5)
        val newer = timer.start(SittingPlan(1, name = "Gompa"))

        timer.stop(older.endAt)
        assertEquals(newer, store.running.value)
        assertEquals(fixture.timeProvider.today().toString(), newer.date)

        timer.stop(newer.endAt)
        assertNull(store.running.value)

        // Closing the screen of one that is over must not lose it before it is recorded.
        val over = finished()
        store.setRunning(over)
        timer.stop(over.endAt)
        assertEquals(over, store.running.value)
    }

    private fun timer(): SittingTimer {
        val settings = mockk<SittingSettingsStore> {
            coEvery { currentDoNotDisturb() } returns false
            every { setups } returns flowOf(SittingSetups())
            coEvery { setupOf(any()) } returns SittingSetup()
        }
        return SittingTimer(AndroidSittingSignals(context, fixture.timeProvider), store, settings, fixture.timeProvider, recorder)
    }

    @Test
    fun aSittingStoppedEarlyKeepsItsWholeMinutesWithoutAnsweringAReminder() = runBlocking {
        val practiceId = tawa()
        val (first, second) = fixture.practiceRepository.findSlotsFor(practiceId)
        fixture.entryWriter().answerInApp(practiceId, fixture.timeProvider.today(), first.id, InAppEntryStatus.COMPLETED)
        val timer = timer()
        suspend fun stopAfter(seconds: Int, sitting: Sitting) {
            val running = sitting.copy(endAt = SystemClock.elapsedRealtime() + (5 * 60 - seconds) * 1000L)
            store.setRunning(running)
            timer.stop(running.endAt)
            recorder.settle()
            assertNull(store.running.value)
            assertNull(store.interrupted.value)
        }

        // From a notification's "Yes", from a time on Today, from the Timer screen, and one under a minute.
        stopAfter(130, finished(slot = SittingSlot(practiceId, first.id)).copy(recorded = true))
        stopAfter(200, finished(slot = SittingSlot(practiceId, second.id)))
        stopAfter(70, finished())
        stopAfter(50, finished())

        assertEquals(
            setOf(Triple(first.id, "COMPLETED", 2), Triple(-1L, "SKIPPED", 3), Triple(-2L, "SKIPPED", 1)),
            entries(practiceId).map { Triple(it.slotId, it.status, it.minutes) }.toSet(),
        )
        val shown = fixture.database.statisticsDao().observeDone().first()
        assertEquals(setOf(2 to false, 3 to true, 1 to true), shown.map { it.minutes to it.interrupted }.toSet())
    }

    private companion object {
        const val NOON = 720
        const val WAIT_MILLIS = 10_000L
    }
}

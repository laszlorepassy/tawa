package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.reminding.AnswerResponder
import hu.repassylaszlo.tawa.reminding.AnswerWorker
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val ORIGIN_DATE = "2026-08-31"
private const val PAST_DATE = "2026-08-20"
private const val EVENING_MINUTE = 20 * 60
private const val AWAIT_TIMEOUT_MS = 5_000L
private const val RESOLVE_DEADLINE_MS = 24 * 3600 * 1000L
private const val STATE_ARMED = "ARMED"
private const val STATE_RESOLVED = "RESOLVED"
private const val ENTRY_SOURCE_IN_APP = "IN_APP"
private const val BOTH_ROUTES = 2

@RunWith(AndroidJUnit4::class)
class EntryWriteParityTest {
    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var entryWriter: EntryWriter

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
        entryWriter = fixture.entryWriter()
    }

    @After
    fun tearDown() = fixture.close()

    @Test
    fun bothRoutesWriteTheSameEntryCreditingTheOccurrenceOriginDate() = runBlocking {
        val (notifyPractice, notifySlot, notifyOcc) = armPractice("Notified")
        val (inAppPractice, inAppSlot, inAppOcc) = armPractice("Answered in app")

        AnswerResponder(entryWriter).answer(notifyOcc, AnswerWorker.STATUS_COMPLETED)

        entryWriter.answerInApp(
            practiceId = inAppPractice,
            date = fixture.timeProvider.today(),
            slotId = inAppSlot,
            status = InAppEntryStatus.COMPLETED,
            occurrenceId = inAppOcc,
        )

        val entries = withTimeout(AWAIT_TIMEOUT_MS) {
            fixture.database.entryDao().observeByDate(ORIGIN_DATE).first { it.size == BOTH_ROUTES }
        }
        val notifyEntry = entries.single { it.practiceId == notifyPractice }
        val inAppEntry = entries.single { it.practiceId == inAppPractice }
        assertEquals(notifySlot, notifyEntry.slotId)
        assertEquals(inAppSlot, inAppEntry.slotId)

        assertEquals(
            notifyEntry.toDomain().copy(practiceId = 0, slotId = null),
            inAppEntry.toDomain().copy(practiceId = 0, slotId = null),
        )
        val today = fixture.timeProvider.today().toString()
        assertTrue(fixture.database.entryDao().findByPracticeAndDate(notifyPractice, today).isEmpty())
        assertTrue(fixture.database.entryDao().findByPracticeAndDate(inAppPractice, today).isEmpty())
        assertEquals(STATE_RESOLVED, fixture.database.reminderOccurrenceDao().findById(notifyOcc)?.state)
        assertEquals(STATE_RESOLVED, fixture.database.reminderOccurrenceDao().findById(inAppOcc)?.state)
    }

    @Test
    fun answerInAppWithNoOccurrenceHandleUpsertsThePastDateAndLeavesTheResolvedOccurrenceUntouched() = runBlocking {
        val (practiceId, slotId) = fixture.seedPracticeWithEnabledSlot(name = "Corrected", minuteOfDay = EVENING_MINUTE)
        val scheduledAt = Instant.parse("${PAST_DATE}T20:00:00Z").toEpochMilliseconds()
        val occurrenceId = fixture.database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = practiceId, slotId = slotId, scheduledDate = PAST_DATE,
                scheduledAtEpochMs = scheduledAt, state = STATE_RESOLVED,
                notifiedAtEpochMs = null, resolveDeadlineMs = scheduledAt + RESOLVE_DEADLINE_MS,
            ),
        )
        fixture.database.entryDao().upsert(
            EntryEntity(
                practiceId = practiceId, date = PAST_DATE, slotId = slotId, status = EntryStatus.MISSED.name,
                value = null, answeredAt = fixture.timeProvider.now().toString(), source = ENTRY_SOURCE_IN_APP,
            ),
        )

        entryWriter.answerInApp(
            practiceId = practiceId,
            date = LocalDate.parse(PAST_DATE),
            slotId = slotId,
            status = InAppEntryStatus.COMPLETED,
            occurrenceId = null,
        )

        val entries = fixture.database.entryDao().findByPracticeAndDate(practiceId, PAST_DATE)
        assertEquals(1, entries.size)
        assertEquals(EntryStatus.COMPLETED.name, entries.single().status)
        assertEquals(
            "a null occurrence handle must never resurrect the already-resolved occurrence",
            STATE_RESOLVED,
            fixture.database.reminderOccurrenceDao().findById(occurrenceId)?.state,
        )
    }

    /** Still unresolved after midnight: both routes have to credit [ORIGIN_DATE]. */
    private suspend fun armPractice(name: String): Triple<Long, Long, Long> {
        val (practiceId, slotId) = fixture.seedPracticeWithEnabledSlot(name = name, minuteOfDay = EVENING_MINUTE)
        val scheduledAt = Instant.parse("${ORIGIN_DATE}T20:00:00Z").toEpochMilliseconds()
        val occId = fixture.database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = practiceId, slotId = slotId, scheduledDate = ORIGIN_DATE,
                scheduledAtEpochMs = scheduledAt, state = STATE_ARMED,
                notifiedAtEpochMs = null, resolveDeadlineMs = scheduledAt + RESOLVE_DEADLINE_MS,
            ),
        )
        return Triple(practiceId, slotId, occId)
    }
}

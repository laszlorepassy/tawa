package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReminderQuestionTest {
    private class FakeAnswers : ReminderAnswering {
        val calls = mutableListOf<String>()

        /** Whether a sitting can be started, as when its reminder or its time is gone. */
        var canStart = true

        override suspend fun complete(occurrenceId: Long) {
            calls += "complete $occurrenceId"
        }

        override suspend fun startSitting(occurrenceId: Long): Boolean {
            calls += "startSitting $occurrenceId"
            return canStart
        }

        override suspend fun startSittingAt(slot: SittingSlot, date: String): Boolean {
            calls += "startSittingAt ${slot.practiceId} ${slot.slotId} $date"
            return canStart
        }

        override suspend fun recordMalas(occurrenceId: Long, malas: Int) {
            calls += "recordMalas $occurrenceId $malas"
        }

        override suspend fun decline(occurrenceId: Long) {
            calls += "decline $occurrenceId"
        }
    }

    private fun notice(type: PracticeType) = Notice(occurrenceId = 7L, practiceName = "Shiné", practiceType = type)

    private fun question(answers: FakeAnswers, taken: MutableList<Long>) =
        ReminderQuestion(answers) { taken += it }

    @Test
    fun `yes of a timed practice takes the reminder down and starts the sitting`() = runTest {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        val after = question(answers, taken).yes(notice(PracticeType.TIMED))

        assertEquals(AfterYes.SITTING_STARTED, after)
        assertEquals(listOf(7L), taken)
        assertEquals(listOf("startSitting 7"), answers.calls)
    }

    @Test
    fun `yes whose sitting cannot start takes the reminder down but reports no started sitting`() = runTest {
        val answers = FakeAnswers().apply { canStart = false }
        val taken = mutableListOf<Long>()

        val after = question(answers, taken).yes(notice(PracticeType.TIMED))

        assertEquals(AfterYes.NOT_STARTED, after)
        assertEquals(listOf(7L), taken)
        assertEquals(listOf("startSitting 7"), answers.calls)
    }

    @Test
    fun `yes of a practice that is only done or not records it as done`() = runTest {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        val after = question(answers, taken).yes(notice(PracticeType.UNTIMED))

        assertEquals(AfterYes.COMPLETED, after)
        assertEquals(listOf(7L), taken)
        assertEquals(listOf("complete 7"), answers.calls)
    }

    @Test
    fun `yes of a mantra practice asks for the malas and keeps the reminder open`() = runTest {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        val after = question(answers, taken).yes(notice(PracticeType.COUNT))

        assertEquals(AfterYes.ASK_MALAS, after)
        assertEquals(emptyList(), taken)
        assertEquals(emptyList(), answers.calls)
    }

    @Test
    fun `the malas given after a yes are recorded and the reminder is taken down`() = runTest {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        question(answers, taken).malas(notice(PracticeType.COUNT), malas = 3)

        assertEquals(listOf(7L), taken)
        assertEquals(listOf("recordMalas 7 3"), answers.calls)
    }

    @Test
    fun `no releases the time and takes the reminder down`() = runTest {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        question(answers, taken).no(notice(PracticeType.TIMED))

        assertEquals(listOf(7L), taken)
        assertEquals(listOf("decline 7"), answers.calls)
    }

    @Test
    fun `later only takes the notice down and keeps the time open`() {
        val answers = FakeAnswers()
        val taken = mutableListOf<Long>()

        question(answers, taken).later(notice(PracticeType.UNTIMED))

        assertEquals(listOf(7L), taken)
        assertEquals(emptyList(), answers.calls)
    }
}

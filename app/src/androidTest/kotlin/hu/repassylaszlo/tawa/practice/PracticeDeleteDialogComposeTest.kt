package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val ENTRY_COUNT = 7

@RunWith(AndroidJUnit4::class)
class PracticeDeleteDialogComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun text(resId: Int, vararg args: Any) =
        ApplicationProvider.getApplicationContext<Context>().getString(resId, *args)

    private fun waitForNodeWithText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showContentFor(practiceId: Long) {
        // The active ones are deleted on their own page, with the same question.
        runBlocking { fixture.practiceRepository.setArchived(practiceId, true) }
        val viewModel = fixture.practiceListViewModel().apply { toggleShowArchived() }
        composeTestRule.setContent {
            PracticesOf(viewModel)
        }
        waitForNodeWithText(requireNotNull(runBlocking { fixture.practiceRepository.findById(practiceId) }).name)
    }

    private fun openDeleteDialog() {
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).performClick()
        composeTestRule.onNodeWithText(text(R.string.practice_list_delete)).performClick()
    }

    @Test
    fun openingDeleteFromTheOverflowMenuNamesThePracticeAndItsExactRecordedAnswerCount() = runBlocking {
        val practiceId = fixture.practiceRepository.create(newPractice(name = "Read"))
        val slotId = fixture.insertEnabledSlot(practiceId)
        repeat(ENTRY_COUNT) { index ->
            fixture.database.entryDao().insert(
                EntryEntity(
                    practiceId = practiceId,
                    date = "2026-09-0${index + 1}",
                    slotId = slotId,
                    status = "COMPLETED",
                    value = null,
                    answeredAt = "2026-09-0${index + 1}T08:00:00Z",
                    source = "IN_APP",
                ),
            )
        }

        showContentFor(practiceId)
        openDeleteDialog()

        waitForNodeWithText(text(R.string.practice_delete_dialog_title, "Read"))
        waitForNodeWithText("7 record")
    }

    @Test
    fun aZeroHistoryPracticesDeleteDialogStatesZeroRecordedAnswersHonestly() = runBlocking {
        val practiceId = fixture.practiceRepository.create(newPractice(name = "Stretch"))

        showContentFor(practiceId)
        openDeleteDialog()

        waitForNodeWithText("0 record")
    }

    @Test
    fun decliningTheDeleteDialogLeavesEveryTableUnchanged() = runBlocking {
        val practiceId = fixture.practiceRepository.create(newPractice(name = "Read"))
        val slotId = fixture.insertEnabledSlot(practiceId)
        fixture.occurrencePlanner.replanAll()
        fixture.database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId,
                date = "2026-09-01",
                slotId = slotId,
                status = "COMPLETED",
                value = null,
                answeredAt = "2026-09-01T08:00:00Z",
                source = "IN_APP",
            ),
        )

        showContentFor(practiceId)
        // Archiving took away the ones that were to come, not those of the past.
        fixture.database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = practiceId,
                slotId = slotId,
                scheduledDate = "2026-08-31",
                scheduledAtEpochMs = 0,
                state = OccurrenceState.RESOLVED,
                resolveDeadlineMs = 0,
            ),
        )
        openDeleteDialog()
        waitForNodeWithText(text(R.string.practice_delete_dialog_title, "Read"))
        composeTestRule.onNodeWithText(text(R.string.action_cancel)).performClick()

        require(fixture.database.practiceDao().findById(practiceId) != null) { "declining must not delete the practice" }
        require(fixture.database.reminderSlotDao().findByPracticeId(practiceId).isNotEmpty()) {
            "declining must not delete reminder slots"
        }
        require(fixture.database.entryDao().findByPracticeId(practiceId).isNotEmpty()) {
            "declining must not delete entries"
        }
        require(fixture.database.reminderOccurrenceDao().findByPracticeId(practiceId).isNotEmpty()) {
            "declining must not delete reminder occurrences"
        }
    }
}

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
import hu.repassylaszlo.tawa.domain.model.Practice
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val PRACTICE_NAME = "Read"

@RunWith(AndroidJUnit4::class)
class PracticeListArchiveComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
        runBlocking {
            fixture.practiceRepository.create(
                Practice(
                    id = 0,
                    name = PRACTICE_NAME,
                    colorArgb = 0,
                    notes = null,
                    archived = false,
                    archivedAt = null,
                    createdAt = Instant.parse("2026-09-01T08:00:00Z"),
                ),
            )
        }
    }

    @After
    fun tearDown() = fixture.close()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun waitForNodeWithText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForNoNodeWithText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun openOverflowMenu() {
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).performClick()
    }

    @Test
    fun archivingAndUnArchivingRoundTripsThePracticeThroughTheListsFilter() {
        val viewModel = fixture.practiceListViewModel()
        composeTestRule.setContent {
            PracticeListRoute(onBack = {}, onCreatePractice = {}, onEditPractice = {}, viewModel = viewModel)
        }
        val archiveLabel = text(R.string.practice_list_archive)
        val unarchiveLabel = text(R.string.practice_list_unarchive)
        val showArchivedLabel = text(R.string.practice_list_show_archived)

        waitForNodeWithText(PRACTICE_NAME)
        openOverflowMenu()
        composeTestRule.onNodeWithText(archiveLabel).performClick()
        waitForNoNodeWithText(PRACTICE_NAME)

        composeTestRule.onNodeWithText(showArchivedLabel).performClick()
        waitForNodeWithText(PRACTICE_NAME)
        openOverflowMenu()
        composeTestRule.onNodeWithText(unarchiveLabel).performClick()
        waitForNoNodeWithText(PRACTICE_NAME)

        composeTestRule.onNodeWithText(showArchivedLabel).performClick()
        waitForNodeWithText(PRACTICE_NAME)
        // A click closes the menu.
        openOverflowMenu()
        composeTestRule.onNodeWithText(archiveLabel).assertExists()
    }
}

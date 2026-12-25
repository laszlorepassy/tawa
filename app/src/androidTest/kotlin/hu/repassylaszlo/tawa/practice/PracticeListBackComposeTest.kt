package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import hu.repassylaszlo.tawa.R
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val PRACTICE_NAME = "Read"

@RunWith(AndroidJUnit4::class)
class PracticeListBackComposeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
        runBlocking {
            fixture.practiceRepository.setArchived(fixture.practiceRepository.create(newPractice(PRACTICE_NAME)), true)
        }
    }

    @After
    fun tearDown() = fixture.close()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun nodeCountWithText(text: String) =
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitForNodeWithText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { nodeCountWithText(text) > 0 }
    }

    private fun waitForNoNodeWithText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { nodeCountWithText(text) == 0 }
    }

    private fun launchArchived() {
        val viewModel = fixture.practiceListViewModel()
        composeTestRule.setContent { PracticesOf(viewModel) }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).performClick()
        composeTestRule.onNodeWithText(text(R.string.practice_list_archived)).performClick()
        waitForNodeWithText(PRACTICE_NAME)
    }

    private fun pressSystemBack() {
        composeTestRule.waitForIdle()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
    }

    private fun openDeleteDialog() {
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).performClick()
        composeTestRule.onNodeWithText(text(R.string.practice_list_delete)).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun theSystemBackGestureLeavesTheArchivedOnesInsteadOfClosingTheApp() {
        launchArchived()

        pressSystemBack()
        waitForNoNodeWithText(PRACTICE_NAME)

        assertFalse("back closed the app instead of leading to the list", composeTestRule.activity.isFinishing)
        waitForNodeWithText(text(R.string.practice_list_empty_active))
    }

    @Test
    fun systemBackWhileTheConfirmationIsUpCancelsTheDeleteAndKeepsTheList() {
        launchArchived()
        openDeleteDialog()
        composeTestRule.onNodeWithText(text(R.string.practice_delete_dialog_confirm)).assertExists()

        pressSystemBack()
        waitForNoNodeWithText(text(R.string.practice_delete_dialog_confirm))

        assertFalse("back closed the app instead of cancelling the delete", composeTestRule.activity.isFinishing)
        composeTestRule.onNodeWithText(PRACTICE_NAME).assertExists()
        assertEquals(
            listOf(PRACTICE_NAME),
            runBlocking { fixture.database.practiceDao().findAllSnapshot() }.map { it.name },
        )
    }
}

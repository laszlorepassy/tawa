package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L

@RunWith(AndroidJUnit4::class)
class PracticeEditorComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    private fun newViewModel() = fixture.practiceEditorViewModel()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    @Test
    fun creatingAPracticeEndToEndPersistsItWithoutReminders() {
        var done = false
        val viewModel = newViewModel()
        composeTestRule.setContent {
            PracticeEditorRoute(practiceId = null, onDone = { done = true }, onBack = {}, viewModel = viewModel)
        }

        composeTestRule.onNodeWithText(text(R.string.practice_editor_name_label)).performTextInput("Drink water")
        composeTestRule.onNodeWithText(text(R.string.practice_editor_save)).performClick()
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { done }

        val persistedPractice = runBlocking { fixture.database.practiceDao().findAllSnapshot().single() }
        assertEquals("Drink water", persistedPractice.name)
        assertTrue(runBlocking { fixture.database.reminderSlotDao().findByPracticeId(persistedPractice.id) }.isEmpty())
    }

    @Test
    fun saveIsBlockedAndNoPracticeIsPersistedWhileTheNameIsEmpty() {
        var done = false
        val viewModel = newViewModel()
        composeTestRule.setContent {
            PracticeEditorRoute(practiceId = null, onDone = { done = true }, onBack = {}, viewModel = viewModel)
        }

        composeTestRule.onNodeWithText(text(R.string.practice_editor_save)).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(text(R.string.practice_editor_name_error)).assertExists()
        assertFalse(done)
        assertTrue(runBlocking { fixture.database.practiceDao().findAllSnapshot() }.isEmpty())
    }
}

package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeEditorCancelComposeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    private fun newViewModel() = fixture.practiceEditorViewModel()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private class EditorHost(var backCount: Int = 0, var doneCount: Int = 0)

    private fun launchEditor(): EditorHost {
        val host = EditorHost()
        val viewModel = newViewModel()
        composeTestRule.setContent {
            PracticeEditorRoute(
                practiceId = null,
                onDone = { host.doneCount++ },
                onBack = { host.backCount++ },
                viewModel = viewModel,
            )
        }
        return host
    }

    private fun typeAName() =
        composeTestRule.onNodeWithText(text(R.string.practice_editor_name_label)).performTextInput("Drink water")

    private fun pressSystemBack() {
        composeTestRule.waitForIdle()
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun assertNoDiscardDialog() =
        composeTestRule.onNodeWithText(text(R.string.practice_editor_discard_title)).assertDoesNotExist()

    @Test
    fun systemBackLeavesImmediatelyWhenNothingHasBeenEdited() {
        val host = launchEditor()

        pressSystemBack()
        composeTestRule.waitForIdle()

        assertEquals(1, host.backCount)
        assertNoDiscardDialog()
    }

    @Test
    fun confirmingTheDiscardLeavesTheEditorAndPersistsNothing() {
        val host = launchEditor()
        typeAName()
        composeTestRule.onNodeWithContentDescription(text(R.string.action_back)).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(text(R.string.practice_editor_discard_confirm)).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, host.backCount)
        assertEquals(0, host.doneCount)
        assertNoDiscardDialog()
        assertTrue(runBlocking { fixture.database.practiceDao().findAllSnapshot() }.isEmpty())
    }

    @Test
    fun dismissingTheDiscardKeepsTheEditorOpenWithTheEditsIntact() {
        val host = launchEditor()
        typeAName()
        pressSystemBack()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(text(R.string.action_cancel)).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, host.backCount)
        assertNoDiscardDialog()
        composeTestRule.onNodeWithText("Drink water").assertExists()
    }
}

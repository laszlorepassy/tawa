package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L

/** Fixed, so that names wrap alike on every device. */
private const val ROW_WIDTH_DP = 360

private const val TWO_LINE_NAME = "A short practice name"

private const val OVERFLOWING_NAME =
    "A very long practice name that keeps going and going, well past what two lines could ever hold, " +
        "repeating itself again and again until there is no doubt at all that it needs a third line " +
        "and then a fourth one too, no matter which device renders it"

@RunWith(AndroidJUnit4::class)
class PracticeListRowMenuComposeTest {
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

    private fun showListWithPracticeNamed(name: String) {
        runBlocking { fixture.practiceRepository.create(newPractice(name = name)) }
        val viewModel = fixture.practiceListViewModel()
        composeTestRule.setContent {
            Box(modifier = Modifier.width(ROW_WIDTH_DP.dp)) {
                PracticeListRoute(onBack = {}, onCreatePractice = {}, onEditPractice = {}, viewModel = viewModel)
            }
        }
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(name, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Whether [name] was cut off: the ellipsis is not part of the semantic text. */
    private fun nameHasVisualOverflow(name: String): Boolean {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeTestRule.onNodeWithText(name, substring = true).fetchSemanticsNode()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.firstOrNull()?.multiParagraph?.didExceedMaxLines == true
    }

    @Test
    fun aNameExceedingTwoLinesIsEllipsized() {
        showListWithPracticeNamed(OVERFLOWING_NAME)

        assertTrue(
            "a name needing more than two lines must be capped at two and end with an ellipsis",
            nameHasVisualOverflow(OVERFLOWING_NAME),
        )
    }
}

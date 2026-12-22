package hu.repassylaszlo.tawa.core.ui.component

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.ui.theme.LightColors
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticeListRoute
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.todayViewModel
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val PRACTICE_NAME = "Stretch"
private const val PRACTICE_COLOR_ARGB = 0xFF2196F3.toInt()
private const val OTHER_PRACTICE_COLOR_ARGB = 0xFF4CAF50.toInt()

@RunWith(AndroidJUnit4::class)
class PracticeNameColourComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    @Test
    fun theDotCarriesThePracticeColourAndTheNameDoesNotOnTheTodayScreen() = runBlocking {
        fixture.practiceRepository.create(practiceWithColor(PRACTICE_NAME, PRACTICE_COLOR_ARGB))
        val viewModel = fixture.todayViewModel()

        composeTestRule.setContent {
            TawaTheme { TodayRoute(onManagePractices = {}, viewModel = viewModel) }
        }
        awaitNodeWithText(PRACTICE_NAME)

        val dot = composeTestRule.onNode(SemanticsMatcher.keyIsDefined(PracticeDotColor), useUnmergedTree = true)
            .fetchSemanticsNode()
        assertEquals("the dot must paint the practice's own colour", Color(PRACTICE_COLOR_ARGB), dot.config[PracticeDotColor])

        val nameNode = composeTestRule.onNodeWithText(PRACTICE_NAME).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        nameNode.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val nameColour = layouts.first().layoutInput.style.color
        assertEquals("the name must render in the text colour", LightColors.onSurface, nameColour)
        assertNotEquals("the name must not render in the practice colour", Color(PRACTICE_COLOR_ARGB), nameColour)
        val annotated = nameNode.config[SemanticsProperties.Text].first { it.text.contains(PRACTICE_NAME) }
        assertTrue(
            "no span of the name may carry the practice colour",
            annotated.spanStyles.none { it.item.color == Color(PRACTICE_COLOR_ARGB) },
        )
    }

    /** Each row's [PracticeDot] carries that practice's own colour, and the names are in the text colour. */
    @Test
    fun eachRowsDotCarriesItsPracticesColourAndTheNamesDoNotOnThePracticeListScreen() = runBlocking {
        fixture.practiceRepository.create(practiceWithColor("Read", PRACTICE_COLOR_ARGB))
        fixture.practiceRepository.create(practiceWithColor("Journal", OTHER_PRACTICE_COLOR_ARGB))
        val viewModel = fixture.practiceListViewModel()

        composeTestRule.setContent {
            TawaTheme {
                PracticeListRoute(onBack = {}, onCreatePractice = {}, onEditPractice = {}, viewModel = viewModel)
            }
        }
        awaitNodeWithText("Read")

        assertEquals(Color(PRACTICE_COLOR_ARGB), dotColourOfRow("Read"))
        assertEquals(Color(OTHER_PRACTICE_COLOR_ARGB), dotColourOfRow("Journal"))
        assertNameInTextColour("Read", PRACTICE_COLOR_ARGB)
        assertNameInTextColour("Journal", OTHER_PRACTICE_COLOR_ARGB)
    }

    private fun practiceWithColor(name: String, colorArgb: Int) = Practice(
        id = 0, name = name, colorArgb = colorArgb, notes = null,
        archived = false, archivedAt = null, createdAt = Instant.parse("2026-09-01T08:00:00Z"),
    )

    private fun awaitNodeWithText(label: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The colour of the one [PracticeDot] whose parent row also holds [name]. */
    private fun dotColourOfRow(name: String): Color =
        composeTestRule.onNode(
            SemanticsMatcher.keyIsDefined(PracticeDotColor) and hasParent(hasAnyDescendant(hasText(name))),
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[PracticeDotColor]

    /** The name is in the text colour, and carries no span in the practice colour [colorArgb]. */
    private fun assertNameInTextColour(name: String, colorArgb: Int) {
        val node = composeTestRule.onNode(hasText(name), useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val nameColour = layouts.first().layoutInput.style.color
        assertEquals("\"$name\" must render in the text colour", LightColors.onSurface, nameColour)
        val annotated = node.config[SemanticsProperties.Text].first { it.text.contains(name) }
        assertTrue(
            "no span of \"$name\" may carry its practice colour",
            annotated.spanStyles.none { it.item.color == Color(colorArgb) },
        )
    }
}

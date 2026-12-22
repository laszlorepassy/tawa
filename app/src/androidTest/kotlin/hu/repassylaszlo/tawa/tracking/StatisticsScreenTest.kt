package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 10_000L

/** The Statistics tab over a real database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StatisticsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
    }

    @After
    fun tearDown() = fixture.close()

    private fun show() {
        val viewModel = fixture.register(
            StatisticsViewModel(
                fixture.database.statisticsDao(),
                fixture.entryWriter(),
                SelfReschedulingCurrentDateSource(fixture.timeProvider),
            ),
        )
        composeTestRule.setContent { StatisticsRoute(onBack = {}, viewModel = viewModel) }
    }

    private fun await(text: String) = composeTestRule.waitUntilAtLeastOneExists(hasText(text), WAIT_MILLIS)

    private fun enter(number: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement(number)
        composeTestRule.onNodeWithText(context.getString(R.string.mala_count_save)).performClick()
    }

    private suspend fun recorded(): Int = fixture.database.statisticsDao().observeDays().first().sumOf { it.malas }

    private fun open(part: StatisticsPart) =
        composeTestRule.onNodeWithText(context.getString(part.label)).performClick()

    @Test
    fun theDaysShowWhatWasDoneWithTheMinutesThatAreKnown(): Unit = runBlocking {
        fixture.presetCreator.create(setOf(PracticePreset.TAWA))
        val tawa = fixture.practiceRepository.observeAll().first().single().id
        val slot = fixture.practiceRepository.findSlotsFor(tawa).first()
        val today = fixture.timeProvider.today()
        show()
        await(context.getString(R.string.stats_empty))

        fixture.entryWriter().answerInApp(tawa, today, slot.id, InAppEntryStatus.COMPLETED, minutes = 10)
        // Said again without the timer: the sitting was still ten minutes long.
        fixture.entryWriter().answerInApp(tawa, today, slot.id, InAppEntryStatus.COMPLETED)
        fixture.entryWriter().addExtra(tawa, today)
        fixture.entryWriter().answerInApp(tawa, today.minusDays(1), slot.id, InAppEntryStatus.MISSED)

        await("2 sittings · 10 min")
        composeTestRule.onNodeWithText("(10 min) · extra", substring = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("TAWA").assertCountEquals(1)

        open(StatisticsPart.MANTRAS)
        await(context.getString(R.string.mantras_empty))
    }

    @Test
    fun anEarlierTotalAndNewMalasAddUpWithoutTouchingTheDays(): Unit = runBlocking {
        fixture.presetCreator.create(setOf(PracticePreset.OTHER_MANTRA))
        show()
        await(context.getString(R.string.stats_mantras))
        open(StatisticsPart.MANTRAS)
        await(context.getString(R.string.mantras_set_total))

        composeTestRule.onNodeWithText(context.getString(R.string.mantras_set_total)).performClick()
        enter("120")
        await("120 malas")
        composeTestRule.onNodeWithText("12,960 mantras").assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_today, 0)).assertIsDisplayed()
        assertEquals(0, recorded())

        composeTestRule.onNodeWithText(context.getString(R.string.mantras_add)).performClick()
        enter("3")
        await("123 malas")
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_today, 3)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_week, 3)).assertIsDisplayed()

        open(StatisticsPart.DAYS)
        await("3 malas")
        open(StatisticsPart.MANTRAS)

        // The total is set, not added: the malas recorded today are part of it.
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_set_total)).performClick()
        enter("200")
        await("200 malas")
        assertEquals(3, recorded())

        await(context.getString(R.string.mantras_undo))
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_undo)).performClick()
        await("197 malas")
        assertEquals(0, recorded())
    }
}

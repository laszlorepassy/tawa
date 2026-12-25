package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 10_000L

/** The Statistics screen over a real database. */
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
                fixture.database.entryDao(),
                SelfReschedulingCurrentDateSource(fixture.timeProvider),
                DayTimes(
                    fixture.database, fixture.database.entryDao(), fixture.entryWriter(), fixture.malaLog(),
                ),
            ),
        )
        composeTestRule.setContent { StatisticsRoute(viewModel = viewModel) }
    }

    private fun await(text: String) = composeTestRule.waitUntilAtLeastOneExists(hasText(text), WAIT_MILLIS)

    @Test
    fun theDaysShowWhatWasDoneWithTheMinutesThatAreKnown(): Unit = runBlocking {
        fixture.presetCreator.create(PracticePreset.TAWA)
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
        composeTestRule.onAllNodesWithText("Gompa").assertCountEquals(1)
    }
}

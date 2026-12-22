package hu.repassylaszlo.tawa.practice

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val NINE_THIRTY = 9 * 60 + 30
private const val SEVEN_PM = 19 * 60
private const val NOON = 12 * 60

@RunWith(AndroidJUnit4::class)
class PracticeListSubtitleComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
    }

    @After
    fun tearDown() = fixture.close()

    private val timeFormat by lazy {
        TimeOfDayFormat(DateFormat.is24HourFormat(context), context.appLocale)
    }

    private fun practice(name: String) = Practice(
        id = 0, name = name, colorArgb = 0, notes = null,
        archived = false, archivedAt = null, createdAt = Instant.parse("2026-09-01T08:00:00Z"),
    )

    private fun slot(minuteOfDay: Int, enabled: Boolean = true) =
        ReminderSlot(id = 0, practiceId = 0, minuteOfDay = minuteOfDay, enabled = enabled)

    private fun showList() {
        val viewModel = fixture.practiceListViewModel()
        composeTestRule.setContent {
            PracticeListRoute(onBack = {}, onCreatePractice = {}, onEditPractice = {}, viewModel = viewModel)
        }
    }

    private fun awaitText(text: String) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(text, useUnmergedTree = true).assertExists()
    }

    @Test
    fun eachRowNamesItsReminders() {
        runBlocking {
            fixture.practiceRepository.create(practice("Walk"), listOf(slot(NINE_THIRTY)))
            fixture.practiceRepository.create(
                practice("TAWA"),
                listOf(slot(NINE_THIRTY), slot(NOON), slot(SEVEN_PM), slot(SEVEN_PM + 1, enabled = false)),
            )
            fixture.practiceRepository.create(practice("Refuge"))
        }
        showList()

        awaitText(timeFormat.format(NINE_THIRTY))
        awaitText(context.resources.getQuantityString(R.plurals.practice_list_summary_reminder_count, 3, 3))
        awaitText("Refuge")
    }

    @Test
    fun anEditedReminderReachesTheRowWithoutAReload() {
        val practiceId = runBlocking { fixture.practiceRepository.create(practice("Walk"), listOf(slot(NINE_THIRTY))) }
        showList()
        awaitText(timeFormat.format(NINE_THIRTY))

        runBlocking {
            val saved = requireNotNull(fixture.practiceRepository.findById(practiceId))
            fixture.practiceRepository.update(saved, listOf(slot(SEVEN_PM)))
        }

        awaitText(timeFormat.format(SEVEN_PM))
    }
}

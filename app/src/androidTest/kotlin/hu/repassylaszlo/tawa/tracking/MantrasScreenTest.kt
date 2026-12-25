package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.practice.practiceColorSwatchTestTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 10_000L

/** The Mantras screen over a real database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MantrasScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var counter: MantraCounter

    private val dao get() = fixture.database.mantraDao()

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
        counter = MantraCounter(fixture.database, dao, fixture.database.entryDao())
    }

    @After
    fun tearDown() = fixture.close()

    private fun show() {
        val viewModel = fixture.register(
            MantrasViewModel(
                dao,
                MantraWriters(counter, fixture.practiceRepository),
                SelfReschedulingCurrentDateSource(fixture.timeProvider),
                fixture.timeProvider,
            ),
        )
        composeTestRule.setContent { MantrasRoute(onEdit = {}, viewModel = viewModel) }
    }

    private fun await(text: String) = composeTestRule.waitUntilAtLeastOneExists(hasText(text), WAIT_MILLIS)

    private fun click(@StringRes label: Int) {
        await(context.getString(label))
        composeTestRule.onNodeWithText(context.getString(label)).performClick()
    }

    private fun chooseInMenu(@StringRes label: Int) {
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.practice_list_more_options))
            .performClick()
        click(label)
    }

    private fun enter(text: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement(text)
        composeTestRule.onNodeWithText(context.getString(R.string.mala_count_save)).performClick()
    }

    private suspend fun recorded(): Int = dao.observeDays().first().sumOf { it.malas }

    private suspend fun names(): List<String> = dao.observePractices().first().map { it.name }

    @Test
    fun theMalasOfADayAreChangedAndTheRestOfTheTotalStays(): Unit = runBlocking {
        fixture.presetCreator.create(PracticePreset.OTHER_MANTRA)
        // Set in a former version, which kept it apart from the days.
        val practices = fixture.database.practiceDao()
        practices.update(practices.findAllSnapshot().single().copy(malaOffset = 194, looseMantras = 5))
        show()
        await("194 malas")

        chooseInMenu(R.string.mantras_change)
        composeTestRule.onNodeWithText(context.getString(R.string.practice_editor_decrement)).assertIsNotEnabled()
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("4")
        composeTestRule.onNodeWithText(context.getString(R.string.practice_editor_decrement)).performClick()
        await(context.getString(R.string.mantras_new_total, "197 malas"))
        assertEquals(0, recorded())
        click(R.string.mala_count_save)
        await("197 malas")
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_today, 3)).assertIsDisplayed()
        assertEquals(3, recorded())

        // Holding the button asks the same, with the number of the day in it.
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_add_one))
            .performTouchInput { longClick() }
        await(context.getString(R.string.mantras_new_total, "197 malas"))
        composeTestRule.onNode(hasSetTextAction()).assert(hasText("3"))
        click(R.string.action_cancel)
        assertEquals(3, recorded())

        chooseInMenu(R.string.mantras_change)
        enter("0")
        await("194 malas")
        assertEquals(0, recorded())
        assertEquals(5, practices.findAllSnapshot().single().looseMantras)

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_add_one)).performClick()
        await("195 malas")
        click(R.string.mantras_undo)
        await("194 malas")
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_add_one)).performClick()
        await("195 malas")
        // The day view changes a day afterwards.
        composeTestRule.onNodeWithText("195 malas").performClick()
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_days)).performClick()
        await("1 mala")
        composeTestRule.onNodeWithText("1 mala").performClick()
        enter("0")
        composeTestRule.waitUntil(WAIT_MILLIS) { runBlocking { recorded() } == 0 }
    }

    @Test
    fun aNewMantraNeedsNoReminderAndIsDeletedWithItsHistory(): Unit = runBlocking {
        show()
        await(context.getString(R.string.mantras_empty))

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_new)).performClick()
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(PracticeColor.CLAY.argb)).performClick()
        enter(" Tara ")
        await("Tara")
        val tara = fixture.practiceRepository.observeAll().first().single()
        assertEquals("Tara", tara.name)
        assertEquals(PracticeColor.CLAY.argb, tara.colorArgb)
        assertEquals(PracticeType.COUNT, tara.practiceType)
        assertEquals(emptyList<Any>(), fixture.practiceRepository.findSlotsFor(tara.id))

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_add_one)).performClick()
        await("1 mala")
        chooseInMenu(R.string.practice_list_delete)
        composeTestRule.onNodeWithText(context.getString(R.string.mantras_delete_body, "1 mala")).assertIsDisplayed()
        click(R.string.practice_delete_dialog_confirm)
        await(context.getString(R.string.mantras_empty))
        assertEquals(0, recorded())
    }

    @Test
    fun theHundredAndEighthTapIsAMalaOfTodayAndCanBeTakenBack(): Unit = runBlocking {
        fixture.presetCreator.create(PracticePreset.OTHER_MANTRA)
        val id = dao.observePractices().first().single().id
        dao.setLoose(id, MANTRAS_PER_MALA - 1)
        show()
        await("0 malas")
        composeTestRule.onNodeWithText("0 malas").performClick()
        await("107")

        composeTestRule.onNodeWithText("107").performClick()
        await("1 mala")
        assertEquals(1, recorded())
        assertEquals(0, dao.findLoose(id))

        click(R.string.mantras_undo)
        await("107")
        assertEquals(0, recorded())

        // From several malas added at once only one mantra goes.
        dao.setLoose(id, 0)
        counter.add(id, fixture.timeProvider.today(), 3)
        counter.stepBack(id, fixture.timeProvider.today())
        assertEquals(2, recorded())
        assertEquals(MANTRAS_PER_MALA - 1, dao.findLoose(id))
    }

    @Test
    fun theChosenOrderStaysAndANewMantraComesLast(): Unit = runBlocking {
        listOf(PracticePreset.AVALOKITESHVARA, PracticePreset.OTHER_MANTRA).forEach { fixture.presetCreator.create(it) }
        val (first, second) = names()
        show()
        // The first three dots are those of the screen, the others are the mantras'.
        composeTestRule.onAllNodesWithContentDescription(context.getString(R.string.practice_list_more_options))[0]
            .performClick()
        click(R.string.mantras_order)
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_move_up, first))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.mantras_move_up, second)).performClick()
        composeTestRule.waitUntil(WAIT_MILLIS) { runBlocking { names() } == listOf(second, first) }

        // An edit keeps the place.
        val moved = fixture.practiceRepository.observeAll().first().single { it.name == second }
        fixture.practiceRepository.update(moved.copy(name = "Tara"))
        fixture.practiceRepository.create(moved.copy(id = 0, name = "Manjushri"))
        assertEquals(listOf("Tara", first, "Manjushri"), names())
    }
}

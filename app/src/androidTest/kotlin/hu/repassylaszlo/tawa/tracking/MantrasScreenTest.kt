package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.ui.component.FactsCard
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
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

/** What the page of a mantra does, over a real database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MantrasScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var log: MalaLog
    private lateinit var counter: MantraCounter

    private val dao get() = fixture.database.mantraDao()

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
        log = fixture.malaLog()
        counter = MantraCounter(dao, fixture.database.entryDao(), log)
    }

    @After
    fun tearDown() = fixture.close()

    /** What the page of the one mantra has of it. */
    private fun show() {
        val viewModel = fixture.register(
            MantrasViewModel(dao, counter, log, SelfReschedulingCurrentDateSource(fixture.timeProvider)),
        )
        composeTestRule.setContent {
            val mantra = viewModel.mantras.collectAsState().value?.singleOrNull()
            var isCounting by remember { mutableStateOf(false) }
            var isChanging by remember { mutableStateOf(false) }
            when {
                mantra == null -> Unit
                isCounting -> MantraCounterScreen(
                    mantra = mantra,
                    onCount = { viewModel.count(mantra.practiceId) },
                    onBack = { isCounting = false },
                )

                else -> Column {
                    MantraTodayCard(
                        onAddMala = { viewModel.addMala(mantra.practiceId) },
                        onChangeMalas = { isChanging = true },
                    )
                    MantraCounterCard(mantra) { isCounting = true }
                    FactsCard(listOf(stringResource(Str.practice_facts_today) to malasText(mantra.today)))
                    if (isChanging) {
                        ChangeMalasDialog(
                            mantra = mantra,
                            onConfirm = { date, malas ->
                                isChanging = false
                                viewModel.setDay(mantra.practiceId, date, malas)
                            },
                            onDismiss = { isChanging = false },
                        )
                    }
                }
            }
        }
    }

    private fun await(text: String) = composeTestRule.waitUntilAtLeastOneExists(hasText(text), WAIT_MILLIS)

    private fun click(@StringRes label: Int) {
        await(context.getString(label))
        composeTestRule.onNodeWithText(context.getString(label)).performClick()
    }

    private fun enter(text: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement(text)
        composeTestRule.onNodeWithText(context.getString(R.string.mala_count_save)).performClick()
    }

    private suspend fun recorded(): Int = dao.observeDays().first().sumOf { it.malas }

    private fun awaitToday(malas: String) = await(malas)

    @Test
    fun theMalasOfTodayAreAddedAndTypedAndTheRestOfTheTotalStays(): Unit = runBlocking {
        fixture.presetCreator.create(PracticePreset.OTHER_MANTRA)
        // Set in a former version, which kept it apart from the days.
        val practices = fixture.database.practiceDao()
        practices.update(practices.findAllSnapshot().single().copy(malaOffset = 194, looseMantras = 5))
        show()
        awaitToday("0 malas")
        click(R.string.mantras_add_one)
        awaitToday("1 mala")

        val pencil = context.getString(R.string.mantras_change)
        composeTestRule.onNodeWithContentDescription(pencil).performClick()
        enter("4")
        awaitToday("4 malas")
        assertEquals(4, recorded())
        composeTestRule.onNodeWithContentDescription(pencil).performClick()
        enter("0")
        awaitToday("0 malas")
        assertEquals(0, recorded())
        val mantra = practices.findAllSnapshot().single()
        assertEquals(194 to 5, mantra.malaOffset to mantra.looseMantras)
    }

    @Test
    fun theHundredAndEighthTapIsAMalaOfTodayAndOneMantraCanBeTakenBack(): Unit = runBlocking {
        fixture.presetCreator.create(PracticePreset.OTHER_MANTRA)
        val id = dao.observePractices().first().single().id
        dao.setLoose(id, MANTRAS_PER_MALA - 1)
        show()
        click(R.string.mantras_counter)
        await("107")

        composeTestRule.onNodeWithText("107").performClick()
        await(context.getString(R.string.mantra_today, "1 mala"))
        assertEquals(1, recorded())
        assertEquals(0, dao.findLoose(id))

        counter.stepBack(id, fixture.timeProvider.today())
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
    fun theChosenOrderStaysAfterAnEditAndANewPracticeComesLast(): Unit = runBlocking {
        listOf(PracticePreset.AVALOKITESHVARA, PracticePreset.OTHER_MANTRA).forEach { fixture.presetCreator.create(it) }
        val viewModel = fixture.practiceListViewModel()
        suspend fun awaitNames(vararg names: String) =
            viewModel.uiState.first { state -> state.items.map { it.practice.name } == names.toList() }

        val before = viewModel.uiState.first { it.items.size == 2 }.items.map { it.practice }
        val (first, second) = before
        viewModel.arrange(listOf(second.id, first.id))
        awaitNames(second.name, first.name)

        fixture.practiceRepository.update(second.copy(name = "Tara"))
        fixture.practiceRepository.create(second.copy(id = 0, name = "Aaron"))
        awaitNames("Tara", first.name, "Aaron")
    }
}

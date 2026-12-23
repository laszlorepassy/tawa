package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.appLanguage
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.awaitRows
import hu.repassylaszlo.tawa.tracking.awaitState
import hu.repassylaszlo.tawa.tracking.todayViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The presets over a real database: only what is ticked comes into being, and only once. */
@RunWith(AndroidJUnit4::class)
class PracticePresetInstrumentedTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(context)
    }

    @After
    fun tearDown() {
        context.appLanguage = AppLanguage.SYSTEM
        fixture.close()
    }

    private suspend fun practices() = fixture.practiceRepository.observeAll().first()

    @Test
    fun nothingStartsTickedAndOnlyTheTickedPresetIsCreated() = runBlocking {
        val viewModel = fixture.todayViewModel()
        viewModel.awaitState("offering the presets") { it.offersPresets }
        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }

        val ticks = composeTestRule.onAllNodes(isToggleable())
        ticks.assertCountEquals(PracticePreset.entries.size)
        composeTestRule.onAllNodes(isToggleable() and isOff()).assertCountEquals(PracticePreset.entries.size)
        composeTestRule.onNodeWithText(context.getString(R.string.presets_add)).assertIsNotEnabled()

        ticks.filterToOne(hasText(context.getString(PracticePreset.TAWA.titleRes.id))).performClick()
        composeTestRule.onNodeWithText(context.getString(R.string.presets_add)).performScrollTo().performClick()

        viewModel.awaitRows(1)
        composeTestRule.onNodeWithText("TAWA").assertIsDisplayed()
        val tawa = practices().single()
        assertEquals("TAWA", tawa.name)
        val slots = fixture.practiceRepository.findSlotsFor(tawa.id).filter { it.enabled }.sortedBy { it.minuteOfDay }
        assertEquals(
            listOf(10, 5, 5, 5, 5, 5, 5, 10),
            slots.map { fixture.practiceRepository.findSittingMinutes(tawa.id, it.id) },
        )
        assertEquals(5, fixture.practiceRepository.findSittingMinutes(tawa.id, slotId = null))
        assertTrue("TAWA must be armed", fixture.armedOccurrenceDates(tawa.id).isNotEmpty())
    }

    @Test
    fun bothZazenSittingsAreTwentyFiveMinutesLong() = runBlocking {
        fixture.presetCreator.create(setOf(PracticePreset.ZAZEN))

        val zazen = practices().single()
        assertEquals("Zazen", zazen.name)
        val slots = fixture.practiceRepository.findSlotsFor(zazen.id).filter { it.enabled }.sortedBy { it.minuteOfDay }
        assertEquals(listOf(6 * 60 + 45, 20 * 60), slots.map { it.minuteOfDay })
        assertEquals(listOf(25, 25), slots.map { fixture.practiceRepository.findSittingMinutes(zazen.id, it.id) })
        assertTrue("Zazen must be armed", fixture.armedOccurrenceDates(zazen.id).isNotEmpty())
    }

    @Test
    fun ngondroArmsNoReminder() = runBlocking {
        fixture.presetCreator.create(setOf(PracticePreset.NGONDRO))

        val names = PracticePreset.NGONDRO.practices.map { context.getString(it.nameRes.id) }
        assertEquals(names, practices().sortedBy { it.id }.map { it.name })
        practices().forEach { assertEquals(emptyList<String>(), fixture.armedOccurrenceDates(it.id)) }
    }

    @Test
    fun aPresetIsNeverCreatedTwice() = runBlocking {
        val both = setOf(PracticePreset.TAWA, PracticePreset.OTHER_MANTRA)
        List(2) { async { fixture.presetCreator.create(both) } }.awaitAll()
        assertEquals(2, practices().size)
        assertEquals(both, fixture.presetCreator.present.first())

        // Adding one more later leaves the rest alone.
        fixture.presetCreator.create(both + PracticePreset.AVALOKITESHVARA)
        assertEquals(3, practices().size)
    }

    @Test
    fun aPresetIsNamedInTheAppsLanguageAndRecognisedInTheOther() = runBlocking {
        val presets = setOf(PracticePreset.AVALOKITESHVARA, PracticePreset.NGONDRO)
        context.appLanguage = AppLanguage.HUNGARIAN
        fixture.presetCreator.create(presets)
        val names = practices().map { it.name }.toSet()
        assertTrue(names.toString(), names.containsAll(listOf("Avalokitésvara mantra", "Gurujóga")))

        context.appLanguage = AppLanguage.ENGLISH
        assertEquals(presets, fixture.presetCreator.present.first())
        fixture.presetCreator.create(presets)
        assertEquals(names, practices().map { it.name }.toSet())
        assertEquals(names.size, practices().size)
    }

    @Test
    fun aPresentPresetCannotBeTickedAgain() {
        composeTestRule.setContent { PresetsScreen(setOf(PracticePreset.TAWA), onAdd = {}, onBack = {}) }

        composeTestRule.onAllNodes(isToggleable()).filterToOne(hasText(context.getString(PracticePreset.TAWA.titleRes.id))).assertIsNotEnabled()
        composeTestRule.onAllNodes(isToggleable() and isOff()).assertCountEquals(PracticePreset.entries.size - 1)
    }
}

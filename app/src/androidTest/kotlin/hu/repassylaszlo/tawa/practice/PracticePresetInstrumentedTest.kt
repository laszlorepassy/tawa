package hu.repassylaszlo.tawa.practice

import android.content.Context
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The templates over a real database, and the button that opens them. */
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
    fun aTapOnATemplateChoosesIt() {
        val chosen = mutableListOf<Pair<PresetPractice, String>>()
        composeTestRule.setContent { PracticeTemplates(onChoose = { practice, name -> chosen += practice to name }) }

        composeTestRule.onNodeWithText(context.getString(R.string.presets_title)).performClick()
        composeTestRule.onNodeWithText("TAWA").performScrollTo().performClick()

        assertEquals(listOf(PracticePreset.TAWA.practice to "TAWA"), chosen)
        composeTestRule.onNodeWithText(context.getString(R.string.action_cancel)).assertDoesNotExist()
    }

    @Test
    fun theFirstAndTheLastTawaSittingAreLonger() = runBlocking {
        val id = fixture.presetCreator.create(PracticePreset.TAWA)

        val slots = fixture.practiceRepository.findSlotsFor(id).filter { it.enabled }.sortedBy { it.minuteOfDay }
        assertEquals(
            listOf(10, 5, 5, 5, 5, 5, 5, 10),
            slots.map { fixture.practiceRepository.findSittingMinutes(id, it.id) },
        )
        assertEquals(5, fixture.practiceRepository.findSittingMinutes(id, slotId = null))
        assertTrue("TAWA must be armed", fixture.armedOccurrenceDates(id).isNotEmpty())
    }

    @Test
    fun bothZazenSittingsAreTwentyFiveMinutesLong() = runBlocking {
        fixture.presetCreator.create(PracticePreset.ZAZEN)

        val zazen = practices().single()
        assertEquals("Zazen", zazen.name)
        val slots = fixture.practiceRepository.findSlotsFor(zazen.id).filter { it.enabled }.sortedBy { it.minuteOfDay }
        assertEquals(listOf(6 * 60 + 45, 20 * 60), slots.map { it.minuteOfDay })
        assertEquals(listOf(25, 25), slots.map { fixture.practiceRepository.findSittingMinutes(zazen.id, it.id) })
        assertTrue("Zazen must be armed", fixture.armedOccurrenceDates(zazen.id).isNotEmpty())
    }

    @Test
    fun ngondroArmsNoReminder() = runBlocking {
        val id = fixture.presetCreator.create(PracticePreset.GURU_YOGA)

        assertEquals(listOf(id), practices().map { it.id })
        practices().forEach { assertEquals(emptyList<String>(), fixture.armedOccurrenceDates(it.id)) }
    }

    @Test
    fun aPresetIsNamedInTheAppsLanguageAndTheDefaultIsRecognisedInTheOther() = runBlocking {
        context.appLanguage = AppLanguage.HUNGARIAN
        fixture.presetCreator.create(PracticePreset.AVALOKITESHVARA)
        fixture.presetCreator.createDefault()
        val names = practices().map { it.name }
        assertTrue(names.toString(), "Avalokitésvara mantra" in names)

        context.appLanguage = AppLanguage.ENGLISH
        fixture.presetCreator.createDefault()
        assertEquals(names, practices().map { it.name })
    }
}

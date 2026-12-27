package hu.repassylaszlo.tawa.portability

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.ui.AndroidTextSource
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.core.ui.appLanguage
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Markdown export with the app's real texts, over a real database. */
@RunWith(AndroidJUnit4::class)
class MarkdownExportInstrumentedTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val range = ExportRange(LocalDate.parse("2026-09-07"), LocalDate.parse("2026-09-08"))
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

    private suspend fun export(): String =
        MarkdownExporter(fixture.practiceRepository, fixture.database.entryDao(), MarkdownTextsFactory(AndroidTextSource(context)))
            .export(range)

    private suspend fun record(practiceId: Long, date: String, value: Int?, minutes: Int? = null) {
        fixture.database.entryDao().upsert(
            EntryEntity(
                practiceId = practiceId, date = date, slotId = 0, status = EntryStatus.COMPLETED.name,
                value = value, answeredAt = "${date}T08:00:00Z", source = "IN_APP", minutes = minutes,
            ),
        )
    }

    @Test
    fun theChosenDaysAreExportedInTheAppsLanguage() = runBlocking {
        listOf(PracticePreset.TAWA, PracticePreset.OTHER_MANTRA).forEach { fixture.presetCreator.create(it) }
        val (sitting, mantra) = fixture.practiceRepository.observeAll().first().sortedBy { it.id }.map { it.id }
        record(sitting, "2026-09-07", null, minutes = 25)
        record(mantra, "2026-09-08", 7)
        record(mantra, "2026-09-09", 50)

        val english = export()
        assertTrue(english, "7 malas" in english && "1 sitting (25 min)" in english && "Gompa" in english)
        assertFalse("The day after the range must stay out", "50" in english)

        context.appLanguage = AppLanguage.HUNGARIAN
        val hungarian = export()
        assertTrue(hungarian, "7 málá" in hungarian && "1 ülés (25 perc)" in hungarian && "Összesen" in hungarian)
        assertTrue(hungarian, "Gyakorlás, 2026. szeptember 7" in hungarian)
    }

    @Test
    fun theDialogShowsBothEndsAndReportsItsButtons() {
        val tapped = mutableListOf<String>()
        composeTestRule.setContent {
            MarkdownExportDialog(
                range = range,
                today = range.to,
                onRange = {},
                actions = MarkdownExportActions(
                    onSave = { tapped += "save" },
                    onShare = { tapped += "share" },
                    onDismiss = {},
                ),
            )
        }

        composeTestRule.onNodeWithText("September 7, 2026").assertIsDisplayed()
        composeTestRule.onNodeWithText("September 8, 2026").assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.markdown_export_save)).performClick()
        composeTestRule.onNodeWithText(context.getString(R.string.markdown_export_share)).performClick()
        assertEquals(listOf("save", "share"), tapped)
    }
}

package hu.repassylaszlo.tawa.practice

import app.cash.turbine.test
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

private val CREATED_AT = Instant.parse("2026-09-01T08:00:00Z")

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeListViewModelTest {
    private val language: LanguageLocale = mockk { every { current() } returns AppLocale("en-US") }

    private fun practice(id: Long, name: String, archived: Boolean) = Practice(
        id = id,
        name = name,
        colorArgb = 0,
        notes = null,
        archived = archived,
        archivedAt = null,
        createdAt = CREATED_AT,
    )

    private fun entryDao(): EntryDao = mockk { every { observeCountsByPractice() } returns flowOf(emptyList()) }

    private fun order(places: Map<Long, Int> = emptyMap()): PracticeOrder =
        mockk { every { this@mockk.places } returns flowOf(places) }

    private fun PracticeListUiState.names() = items.map { it.practice.name }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the list is alphabetical by name, ignoring case and accents`() = runTest {
        // A plain String comparison would put the lowercase and the accented name last.
        val practices = MutableStateFlow(
            listOf(
                practice(1, "Work in the garden", archived = false),
                practice(2, "Évening tea", archived = false),
                practice(3, "afternoon walk", archived = false),
                practice(4, "Dinner before ten", archived = false),
            ),
        )
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            assertEquals(
                listOf("afternoon walk", "Dinner before ten", "Évening tea", "Work in the garden"),
                awaitItem().names(),
            )
        }
    }

    @Test
    fun `the archived filter is alphabetical too`() = runTest {
        val practices = MutableStateFlow(
            listOf(practice(1, "Zen", archived = true), practice(2, "Drink water", archived = true)),
        )
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            assertTrue(awaitItem().items.isEmpty())

            viewModel.toggleShowArchived()

            assertEquals(listOf("Drink water", "Zen"), awaitItem().names())
        }
    }

    @Test
    fun `the active filter shows only non-archived practices by default`() = runTest {
        val practices =
            MutableStateFlow(listOf(practice(1, "Read", archived = false), practice(2, "Old", archived = true)))
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(listOf("Read"), state.names())
            assertFalse(state.showArchived)
        }
    }

    @Test
    fun `toggling the filter shows only archived practices`() = runTest {
        val practices =
            MutableStateFlow(listOf(practice(1, "Read", archived = false), practice(2, "Old", archived = true)))
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            assertEquals(listOf("Read"), awaitItem().names())

            viewModel.toggleShowArchived()

            val state = awaitItem()
            assertEquals(listOf("Old"), state.names())
            assertTrue(state.showArchived)
            // The dialogs of the other tabs offer these.
            assertEquals(listOf("Read"), state.active.map { it.practice.name })
        }
    }

    @Test
    fun `archiving a practice calls the repository and moves it out of the active filter`() = runTest {
        val practices = MutableStateFlow(listOf(practice(1, "Read", archived = false)))
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
            coEvery { setArchived(1L, true) } coAnswers {
                practices.value = practices.value.map { it.copy(archived = true) }
            }
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            assertEquals(listOf("Read"), awaitItem().names())

            viewModel.setArchived(1L, true)

            val state = awaitItem()
            assertTrue(state.items.isEmpty())
            coVerify(exactly = 1) { practiceRepository.setArchived(1L, true) }
        }
    }

    @Test
    fun `un-archiving round-trips a practice back into the active filter`() = runTest {
        val practices = MutableStateFlow(listOf(practice(1, "Read", archived = true)))
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns MutableStateFlow(emptyMap())
            coEvery { setArchived(1L, false) } coAnswers {
                practices.value = practices.value.map { it.copy(archived = false) }
            }
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            assertTrue(awaitItem().items.isEmpty())

            viewModel.setArchived(1L, false)

            val state = awaitItem()
            assertEquals(listOf("Read"), state.names())
        }
    }

    @Test
    fun `each row carries its own practice's reminder slots`() = runTest {
        val practices =
            MutableStateFlow(listOf(practice(1, "Walk", archived = false), practice(2, "Drink", archived = false)))
        val walk = listOf(ReminderSlot(10, 1, 570, enabled = true))
        val drink = listOf(ReminderSlot(20, 2, 600, enabled = true), ReminderSlot(21, 2, 900, enabled = true))
        val slots = MutableStateFlow(mapOf(1L to walk, 2L to drink))
        val practiceRepository = mockk<PracticeRepository> {
            every { observeAll() } returns practices
            every { reminderSlots } returns slots
        }
        val viewModel = PracticeListViewModel(practiceRepository, entryDao(), order(), language)

        viewModel.uiState.test {
            val items = awaitItem().items
            assertEquals(listOf("Drink", "Walk"), items.map { it.practice.name })
            assertEquals(listOf(drink, walk), items.map { it.slots })

            slots.value = mapOf(1L to drink)

            assertEquals(listOf(emptyList(), drink), awaitItem().items.map { it.slots })
        }
    }
}

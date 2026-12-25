package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

private const val EXISTING_PRACTICE_ID = 7L
private val NOW = Instant.parse("2026-09-01T08:00:00Z")
private val TODAY = LocalDate.parse("2026-09-01")

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeEditorViewModelTest {
    private val practiceRepository = mockk<PracticeRepository> {
        every { findEarlierMalas } returns { 0 }
    }
    private val timeProvider = mockk<TimeProvider> {
        every { now() } returns NOW
        every { today() } returns TODAY
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel() = PracticeEditorViewModel(practiceRepository, timeProvider)

    @Test
    fun `save is blocked and no practice is created while the name is empty`() = runTest {
        val viewModel = newViewModel()

        viewModel.save()

        assertTrue(viewModel.uiState.value.nameError)
        coVerify(exactly = 0) { practiceRepository.create(any(), any()) }
    }

    @Test
    fun `a template fills the form, which is then the user's to change, and nothing is saved by it`() = runTest {
        PracticePreset.entries.forEach { preset ->
            val template = preset.practice
            val viewModel = newViewModel()
            viewModel.onNotesChange("mine")
            viewModel.useTemplate(template, "Template")

            val state = viewModel.uiState.value
            assertEquals("Template", state.name)
            assertEquals(template.color.argb, state.colorArgb)
            assertEquals(template.type, state.practiceType)
            assertEquals(template.timerMinutes, state.timerMinutes)
            assertEquals(template.dailyGoal, state.dailyGoal, preset.name)
            assertEquals(template.toSlots(), state.slots)
            assertEquals("mine", state.notes)
            assertTrue(state.isDirty)

            viewModel.onNameChange("My own")
            assertEquals("My own", viewModel.uiState.value.name)
        }
        coVerify(exactly = 0) { practiceRepository.create(any(), any()) }
    }

    @Test
    fun `save is blocked while the name is whitespace-only`() = runTest {
        val viewModel = newViewModel()
        viewModel.onNameChange("   ")

        viewModel.save()

        assertTrue(viewModel.uiState.value.nameError)
        coVerify(exactly = 0) { practiceRepository.create(any(), any()) }
    }

    @Test
    fun `changing the name after a blocked save clears the error`() = runTest {
        val viewModel = newViewModel()
        viewModel.save()
        assertTrue(viewModel.uiState.value.nameError)

        viewModel.onNameChange("Drink water")

        assertFalse(viewModel.uiState.value.nameError)
    }

    @Test
    fun `a valid save creates a new practice with a trimmed name and no reminders`() = runTest {
        val practiceSlot = slot<Practice>()
        coEvery { practiceRepository.create(capture(practiceSlot), emptyList()) } returns 42L
        val viewModel = newViewModel()
        viewModel.onNameChange("  Drink water  ")
        viewModel.onNotesChange("  ")

        viewModel.save()

        assertEquals("Drink water", practiceSlot.captured.name)
        assertNull(practiceSlot.captured.notes)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `earlier malas are saved only when they were changed`() = runTest {
        val mantra = Practice(
            id = EXISTING_PRACTICE_ID,
            name = "Vajrasattva",
            colorArgb = 0,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = NOW,
            practiceType = PracticeType.COUNT,
        )
        coEvery { practiceRepository.findById(EXISTING_PRACTICE_ID) } returns mantra
        coEvery { practiceRepository.findSlotsFor(EXISTING_PRACTICE_ID) } returns emptyList()
        every { practiceRepository.findEarlierMalas } returns { 194 }
        coEvery { practiceRepository.update(any(), any(), any()) } returns Unit
        val viewModel = newViewModel()
        viewModel.startEdit(EXISTING_PRACTICE_ID)
        assertEquals(194, viewModel.uiState.value.earlierMalas)

        viewModel.onNameChange("Mantra")
        viewModel.save()
        coVerify(exactly = 1) { practiceRepository.update(any(), any(), null) }

        viewModel.onPracticeChange(PracticeAction.EarlierMalas(50_000))
        assertTrue(viewModel.uiState.value.isDirty)
        viewModel.save()
        coVerify(exactly = 1) { practiceRepository.update(any(), any(), 50_000) }
    }

    @Test
    fun `starting an edit loads the existing practice and its reminders`() = runTest {
        val slots = listOf(ReminderSlot(3L, EXISTING_PRACTICE_ID, MORNING_MINUTE_OF_DAY_TEST, enabled = false))
        val existing = Practice(
            id = EXISTING_PRACTICE_ID,
            name = "Read",
            colorArgb = 0xFF1E88E5.toInt(),
            notes = "Any book counts",
            archived = false,
            archivedAt = null,
            createdAt = NOW,
        )
        coEvery { practiceRepository.findById(EXISTING_PRACTICE_ID) } returns existing
        coEvery { practiceRepository.findSlotsFor(EXISTING_PRACTICE_ID) } returns slots
        val viewModel = newViewModel()

        viewModel.startEdit(EXISTING_PRACTICE_ID)

        val state = viewModel.uiState.value
        assertEquals(EXISTING_PRACTICE_ID, state.practiceId)
        assertEquals("Read", state.name)
        assertEquals(slots, state.slots)
    }

    @Test
    fun `saving an edited practice calls update, not create, and keeps its reminders`() = runTest {
        val existing = Practice(
            id = EXISTING_PRACTICE_ID,
            name = "Read",
            colorArgb = 0,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = NOW,
        )
        coEvery { practiceRepository.findById(EXISTING_PRACTICE_ID) } returns existing
        coEvery { practiceRepository.findSlotsFor(EXISTING_PRACTICE_ID) } returns emptyList()
        coEvery { practiceRepository.update(any(), any()) } returns Unit
        val viewModel = newViewModel()
        viewModel.startEdit(EXISTING_PRACTICE_ID)

        viewModel.onNameChange("Read daily")
        viewModel.save()

        coVerify(exactly = 1) {
            practiceRepository.update(match { it.name == "Read daily" }, emptyList())
        }
        coVerify(exactly = 0) { practiceRepository.create(any(), any()) }
    }

    @Test
    fun `a new practice is saved with the default timer length unless changed`() = runTest {
        val saved = mutableListOf<Practice>()
        coEvery { practiceRepository.create(capture(saved), any()) } returns 42L
        val viewModel = newViewModel()
        viewModel.onNameChange("Meditate")

        viewModel.save()
        viewModel.onPracticeChange(PracticeAction.TimerMinutes(25))
        viewModel.save()

        assertEquals(listOf(5, 25), saved.map { it.timerMinutes })
    }

    @Test
    fun `the timer length is clamped to 1 to 180 minutes`() = runTest {
        val viewModel = newViewModel()

        viewModel.onPracticeChange(PracticeAction.TimerMinutes(0))
        assertEquals(1, viewModel.uiState.value.timerMinutes)

        viewModel.onPracticeChange(PracticeAction.TimerMinutes(500))
        assertEquals(180, viewModel.uiState.value.timerMinutes)
    }

    @Test
    fun `editing loads the timer length, and saving keeps or changes it`() = runTest {
        val existing = Practice(
            id = EXISTING_PRACTICE_ID,
            name = "Meditate",
            colorArgb = 0,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = NOW,
            timerMinutes = 30,
        )
        coEvery { practiceRepository.findById(EXISTING_PRACTICE_ID) } returns existing
        coEvery { practiceRepository.findSlotsFor(EXISTING_PRACTICE_ID) } returns emptyList()
        val saved = mutableListOf<Practice>()
        coEvery { practiceRepository.update(capture(saved), any()) } returns Unit
        val viewModel = newViewModel()
        viewModel.startEdit(EXISTING_PRACTICE_ID)
        assertEquals(30, viewModel.uiState.value.timerMinutes)
        assertFalse(viewModel.uiState.value.isDirty)

        viewModel.save()
        viewModel.onPracticeChange(PracticeAction.TimerMinutes(45))
        assertTrue(viewModel.uiState.value.isDirty)
        viewModel.save()

        assertEquals(listOf(30, 45), saved.map { it.timerMinutes })
    }


    @Test
    fun `a new practice's goal follows its reminder times up to six until it is set by hand`() = runTest {
        val viewModel = newViewModel()

        repeat(3) { viewModel.onSlotAction(SlotAction.Add) }
        assertEquals(3, viewModel.uiState.value.dailyGoal)
        repeat(5) { viewModel.onSlotAction(SlotAction.Add) }
        assertEquals(6, viewModel.uiState.value.dailyGoal)

        viewModel.onPracticeChange(PracticeAction.DailyGoal(4))
        viewModel.onSlotAction(SlotAction.Add)
        assertEquals(4, viewModel.uiState.value.dailyGoal)
        viewModel.onPracticeChange(PracticeAction.DailyGoal(0))
        assertEquals(1, viewModel.uiState.value.dailyGoal)
    }

    @Test
    fun `an untimed practice is saved with a goal of no more than its reminder times`() = runTest {
        val saved = mutableListOf<Practice>()
        coEvery { practiceRepository.create(capture(saved), any()) } returns 42L
        val viewModel = newViewModel()
        viewModel.onNameChange("Yoga")
        viewModel.onPracticeChange(PracticeAction.DailyGoal(21))

        viewModel.onPracticeChange(PracticeAction.Type(PracticeType.UNTIMED))
        assertEquals(1, viewModel.uiState.value.dailyGoal)
        repeat(2) { viewModel.onSlotAction(SlotAction.Add) }
        assertEquals(2, viewModel.uiState.value.highestGoal)
        viewModel.save()

        assertEquals(DailyGoal(2, PracticeType.UNTIMED), saved.single().goal)
    }

    @Test
    fun `a mantra practice is saved with its type and its goal in malas`() = runTest {
        val saved = mutableListOf<Practice>()
        coEvery { practiceRepository.create(capture(saved), any()) } returns 42L
        val viewModel = newViewModel()
        viewModel.onNameChange("Mantra")

        viewModel.onPracticeChange(PracticeAction.Type(PracticeType.COUNT))
        viewModel.onPracticeChange(PracticeAction.DailyGoal(21))
        viewModel.save()

        assertEquals(DailyGoal(21, PracticeType.COUNT), saved.single().goal)
    }

    @Test
    fun `adding a reminder appends an enabled slot at the default time`() = runTest {
        val viewModel = newViewModel()

        viewModel.onSlotAction(SlotAction.Add)

        val slot = viewModel.uiState.value.slots.single()
        assertTrue(slot.enabled)
        assertEquals(MORNING_MINUTE_OF_DAY_TEST, slot.minuteOfDay)
    }

    @Test
    fun `removing a slot by index drops only that slot`() = runTest {
        val viewModel = newViewModel()
        viewModel.onSlotAction(SlotAction.Add)
        viewModel.onSlotAction(SlotAction.Add)

        viewModel.onSlotAction(SlotAction.Remove(0))

        assertEquals(1, viewModel.uiState.value.slots.size)
    }

    @Test
    fun `disabling a slot flips only its enabled flag`() = runTest {
        val viewModel = newViewModel()
        viewModel.onSlotAction(SlotAction.Add)

        viewModel.onSlotAction(SlotAction.SetEnabled(0, false))

        assertFalse(viewModel.uiState.value.slots.single().enabled)
    }

    @Test
    fun `changing a slot's time is bounded to a single day and reaches only the targeted slot`() = runTest {
        val viewModel = newViewModel()
        viewModel.onSlotAction(SlotAction.Add)
        viewModel.onSlotAction(SlotAction.Add)

        viewModel.onSlotAction(SlotAction.SetTime(1, MINUTES_PER_DAY_TEST + 30))

        val slots = viewModel.uiState.value.slots
        assertEquals(480, slots[0].minuteOfDay)
        assertEquals(MINUTES_PER_DAY_TEST - 1, slots[1].minuteOfDay)
    }

    @Test
    fun `save is never blocked by a missing reminder time — the practice is accepted with none armed`() = runTest {
        coEvery { practiceRepository.create(any(), any()) } returns 1L
        val viewModel = newViewModel()
        viewModel.onNameChange("Meditate")

        viewModel.save()

        assertFalse(viewModel.uiState.value.nameError)
        coVerify(exactly = 1) { practiceRepository.create(any(), emptyList()) }
    }

    @Test
    fun `a practice saved with a reminder time passes that single slot through to the repository`() = runTest {
        coEvery { practiceRepository.create(any(), any()) } returns 1L
        val viewModel = newViewModel()
        viewModel.onNameChange("Meditate")
        viewModel.onSlotAction(SlotAction.Add)

        viewModel.save()

        coVerify(exactly = 1) {
            practiceRepository.create(any(), match { it.size == 1 && it.single().enabled })
        }
    }

    @Test
    fun `a freshly opened create form is not dirty`() = runTest {
        val viewModel = newViewModel()

        viewModel.startCreate()

        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `typing a name makes the form dirty and clearing it back to empty makes it clean again`() = runTest {
        val viewModel = newViewModel()

        viewModel.onNameChange("Drink water")
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onNameChange("")
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `editing the notes makes the form dirty and undoing it makes it clean again`() = runTest {
        val viewModel = newViewModel()

        viewModel.onNotesChange("Any book counts")
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onNotesChange("")
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `picking a different colour makes the form dirty and picking the original back makes it clean`() = runTest {
        val viewModel = newViewModel()
        val original = viewModel.uiState.value.colorArgb
        val other = PracticePalette.ARGB.first { it != original }

        viewModel.onColorChange(other)
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onColorChange(original)
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `adding a reminder time makes the form dirty and removing it again makes it clean`() = runTest {
        val viewModel = newViewModel()

        viewModel.onSlotAction(SlotAction.Add)
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onSlotAction(SlotAction.Remove(0))
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `rescheduling a loaded practice's reminder slot makes the form dirty and restoring its time cleans it`() =
        runTest {
            stubExistingPractice(
                slots = listOf(
                    ReminderSlot(
                        id = 3L,
                        practiceId = EXISTING_PRACTICE_ID,
                        minuteOfDay = MORNING_MINUTE_OF_DAY_TEST,
                        enabled = true,
                    ),
                ),
            )
            val viewModel = newViewModel()
            viewModel.startEdit(EXISTING_PRACTICE_ID)
            assertFalse(viewModel.uiState.value.isDirty)

            viewModel.onSlotAction(SlotAction.SetTime(0, MORNING_MINUTE_OF_DAY_TEST + 1))
            assertTrue(viewModel.uiState.value.isDirty)

            viewModel.onSlotAction(SlotAction.SetTime(0, MORNING_MINUTE_OF_DAY_TEST))
            assertFalse(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `a reminder's own sitting length is bounded, and can be given up again`() = runTest {
        val viewModel = newViewModel()
        viewModel.onSlotAction(SlotAction.Add)
        fun length() = viewModel.uiState.value.slots.single().timerMinutes
        assertNull(length())

        viewModel.onSlotAction(SlotAction.SetTimerMinutes(0, 500))
        assertEquals(180, length())

        viewModel.onSlotAction(SlotAction.SetTimerMinutes(0, null))
        assertNull(length())
    }

    @Test
    fun `disabling a loaded practice's reminder slot makes the form dirty`() = runTest {
        stubExistingPractice(
            slots = listOf(
                ReminderSlot(
                    id = 3L,
                    practiceId = EXISTING_PRACTICE_ID,
                    minuteOfDay = MORNING_MINUTE_OF_DAY_TEST,
                    enabled = true,
                ),
            ),
        )
        val viewModel = newViewModel()
        viewModel.startEdit(EXISTING_PRACTICE_ID)

        viewModel.onSlotAction(SlotAction.SetEnabled(0, false))

        assertTrue(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `a blocked save leaves an untouched form clean — a validation error is not an edit`() = runTest {
        val viewModel = newViewModel()

        viewModel.save()

        assertTrue(viewModel.uiState.value.nameError)
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `a loaded existing practice starts clean and stays clean until a field actually changes`() = runTest {
        stubExistingPractice()
        val viewModel = newViewModel()

        viewModel.startEdit(EXISTING_PRACTICE_ID)

        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun `renaming a loaded practice makes it dirty and restoring the loaded name makes it clean again`() = runTest {
        stubExistingPractice()
        val viewModel = newViewModel()
        viewModel.startEdit(EXISTING_PRACTICE_ID)

        viewModel.onNameChange("Read more")
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onNameChange("Read")
        assertFalse(viewModel.uiState.value.isDirty)
    }

    private fun stubExistingPractice(slots: List<ReminderSlot> = emptyList()) {
        val existing = Practice(
            id = EXISTING_PRACTICE_ID,
            name = "Read",
            colorArgb = PracticePalette.DEFAULT,
            notes = "Any book counts",
            archived = false,
            archivedAt = null,
            createdAt = NOW,
        )
        coEvery { practiceRepository.findById(EXISTING_PRACTICE_ID) } returns existing
        coEvery { practiceRepository.findSlotsFor(EXISTING_PRACTICE_ID) } returns slots
    }
}

private const val MINUTES_PER_DAY_TEST = 24 * 60

/** The same as the ViewModel's `DEFAULT_MINUTE_OF_DAY` (08:00). */
private const val MORNING_MINUTE_OF_DAY_TEST = 480

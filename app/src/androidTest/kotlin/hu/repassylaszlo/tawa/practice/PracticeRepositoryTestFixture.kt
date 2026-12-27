package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room3.Room
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.AndroidTextSource
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import hu.repassylaszlo.tawa.scheduling.FakeTimeProvider
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.insertPractice
import io.mockk.mockk
import kotlin.time.Instant
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private const val RESOLVE_DEADLINE_HOURS = 24L
private const val STATE_ARMED = "ARMED"
private const val MORNING_MINUTE_OF_DAY = 480

private const val SCOPE_DRAIN_TIMEOUT_MS = 5_000L

private val FIXED_INSTANT: Instant = Instant.parse("2026-09-01T08:00:00Z")

class PracticeRepositoryTestFixture(internal val context: Context) {
    val database: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    val timeProvider: TimeProvider = FakeTimeProvider(FIXED_INSTANT)

    /**
     * Shared by [occurrencePlanner] and [practiceRepository], so that a test can verify what either of them cancels.
     */
    val alarmScheduler: AlarmScheduler = mockk(relaxed = true)
    val occurrencePlanner: OccurrencePlanner
    val practiceRepository: PracticeRepository
    val presetCreator: PresetCreator

    /** In creation order; [close] stops them in reverse. */
    private val viewModels = mutableListOf<ViewModel>()

    init {
        occurrencePlanner = OccurrencePlanner(
            database.daos(),
            alarmScheduler,
            timeProvider,
            RESOLVE_DEADLINE_HOURS,
        )
        val daos = database.daos()
        practiceRepository = PracticeRepository(
            daos,
            database,
            occurrencePlanner,
            timeProvider,
            alarmScheduler,
        )
        presetCreator =
            PresetCreator(practiceRepository, database.practiceDao(), database, timeProvider, PresetNames(AndroidTextSource(context)))
    }

    suspend fun insertEnabledSlot(practiceId: Long, minuteOfDay: Int = MORNING_MINUTE_OF_DAY): Long =
        database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = practiceId, minuteOfDay = minuteOfDay, enabled = true),
        )

    /** Written in one transaction, so that no observer sees the practice without its reminder. */
    suspend fun seedPracticeWithEnabledSlot(
        name: String = "Meditate",
        minuteOfDay: Int = MORNING_MINUTE_OF_DAY,
    ): SeededPractice = database.inTransaction {
        val practiceId = database.insertPractice(name = name)
        SeededPractice(practiceId = practiceId, slotId = insertEnabledSlot(practiceId, minuteOfDay))
    }

    /** The dates [OccurrencePlanner] has armed for [practiceId]. */
    suspend fun armedOccurrenceDates(practiceId: Long): List<String> =
        database.reminderOccurrenceDao().findByPracticeId(practiceId)
            .filter { it.state == STATE_ARMED }
            .map { it.scheduledDate }

    /** Has [close] stop [viewModel] before the database is closed. */
    fun <T : ViewModel> register(viewModel: T): T {
        viewModels += viewModel
        return viewModel
    }

    fun practiceListViewModel(): PracticeListViewModel =
        register(
            PracticeListViewModel(
                practiceRepository,
                database.entryDao(),
                PracticeOrder(database, database.mantraDao()),
                LanguageLocale(AndroidTextSource(context)),
            ),
        )

    fun practiceEditorViewModel(): PracticeEditorViewModel =
        register(PracticeEditorViewModel(practiceRepository, timeProvider))

    /** Stops every registered ViewModel first: one still collecting would query a closed database. */
    fun close() {
        runBlocking {
            withTimeoutOrNull(SCOPE_DRAIN_TIMEOUT_MS) {
                viewModels.asReversed().forEach { viewModel ->
                    viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()
                }
            }
        }
        viewModels.clear()
        database.close()
    }
}

data class SeededPractice(val practiceId: Long, val slotId: Long)

fun newPractice(name: String = "Read"): Practice = Practice(
    id = 0,
    name = name,
    colorArgb = 0,
    notes = null,
    archived = false,
    archivedAt = null,
    createdAt = FIXED_INSTANT,
)

/** The list of practices over [viewModel], without what the rows do. */
@Composable
internal fun PracticesOf(viewModel: PracticeListViewModel) {
    val state by viewModel.uiState.collectAsState()
    val actions = PracticeListActions(
        onToggleShowArchived = viewModel::toggleShowArchived,
        onRestore = { viewModel.setArchived(it, false) },
        onDelete = viewModel::delete,
    )
    PracticeListScreen(state, actions)
}

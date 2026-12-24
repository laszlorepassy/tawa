package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.sync.knowsDefaultPractice
import hu.repassylaszlo.tawa.sync.nameDefaultPractice
import java.time.Instant
import java.time.LocalTime
import java.time.temporal.ChronoField
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val LONGER_SITTING_MINUTES = 10
private const val ZAZEN_MINUTES = 25

/** Minutes since midnight for each `HH:mm`. */
private fun times(vararg times: String): List<Int> = times.map { LocalTime.parse(it).get(ChronoField.MINUTE_OF_DAY) }

/** One practice of a [PracticePreset], before it has an id. */
data class PresetPractice(
    val nameRes: Str,
    val type: PracticeType,
    val color: PracticeColor,
    val dailyGoal: Int = 1,
    /** Minutes since midnight. */
    val reminders: List<Int> = emptyList(),
    /** Times the editor lists but that do not ring until they are switched on there. */
    val disabledReminders: List<Int> = emptyList(),
    /** How long a sitting is, unless [lengths] says otherwise. */
    val timerMinutes: Int = DEFAULT_TIMER_MINUTES,
    /** The reminders whose sitting is not [timerMinutes] long, with its length. */
    val lengths: Map<Int, Int> = emptyMap(),
) {
    fun toPractice(name: String, createdAt: Instant): Practice = Practice(
        id = 0,
        name = name,
        colorArgb = color.argb,
        notes = null,
        archived = false,
        archivedAt = null,
        createdAt = createdAt,
        timerMinutes = timerMinutes,
        practiceType = type,
        dailyGoal = dailyGoal,
    )

    fun toSlots(): List<ReminderSlot> =
        (reminders.map { it to true } + disabledReminders.map { it to false })
            .sortedBy { (minuteOfDay, _) -> minuteOfDay }
            .map { (minuteOfDay, enabled) ->
                ReminderSlot(
                    id = 0,
                    practiceId = 0,
                    minuteOfDay = minuteOfDay,
                    enabled = enabled,
                    timerMinutes = lengths[minuteOfDay],
                )
            }
}

/** The evening mantra time shared by every counted preset. */
private val EVENING = times("20:30")

/** The ready-made setups offered as ticks. */
enum class PracticePreset(val titleRes: Str, val practices: List<PresetPractice>) {
    /** Eight sittings through the day, the first and the last of them longer. */
    TAWA(
        PresetPractice(
            nameRes = Str.preset_tawa,
            type = PracticeType.TIMED,
            color = PracticeColor.BLUE,
            dailyGoal = 8,
            reminders = times("06:00", "07:25", "09:45", "13:20", "16:00", "18:00", "20:00", "22:00"),
            lengths = times("06:00", "22:00").associateWith { LONGER_SITTING_MINUTES },
        ),
    ),

    /** A sitting in the morning and one in the evening. */
    ZAZEN(
        PresetPractice(
            nameRes = Str.preset_zazen,
            type = PracticeType.TIMED,
            color = PracticeColor.INDIGO,
            dailyGoal = 2,
            reminders = times("06:45", "20:00"),
            timerMinutes = ZAZEN_MINUTES,
        ),
    ),

    /** Only done or not done, whenever it suits. Everybody gets it once, see [DefaultPractice]. */
    MOVEMENT(PresetPractice(Str.preset_movement, PracticeType.UNTIMED, PracticeColor.LIME)),
    AVALOKITESHVARA(
        PresetPractice(Str.preset_avalokiteshvara, PracticeType.COUNT, PracticeColor.SAND, reminders = EVENING),
    ),
    OTHER_MANTRA(
        PresetPractice(Str.preset_other_mantra, PracticeType.COUNT, PracticeColor.SAGE, reminders = EVENING),
    ),

    /** The five foundation practices. Their evening time is switched off, or all five would ring at once. */
    NGONDRO(
        Str.preset_ngondro,
        listOf(
            Str.preset_refuge to PracticeColor.CLAY,
            Str.preset_bodhicitta to PracticeColor.ROSE,
            Str.preset_vajrasattva to PracticeColor.TEAL,
            Str.preset_mandala to PracticeColor.OLIVE,
            Str.preset_guru_yoga to PracticeColor.LAVENDER,
        ).map { (nameRes, color) -> PresetPractice(nameRes, PracticeType.COUNT, color, disabledReminders = EVENING) },
    ),
    ;

    constructor(practice: PresetPractice) : this(practice.nameRes, listOf(practice))

    companion object {
        val DEFAULT = MOVEMENT
    }
}

/** The names of the presets' practices, which become the user's own text once the practice is created. */
class PresetNames @Inject constructor(private val texts: TextSource) {
    /** In the language the app is shown in. */
    fun current(practice: PresetPractice): String = texts.current().get(practice.nameRes)

    /**
     * A practice still under its preset name and type; a renamed one is the user's own by then. It counts in
     * any language, or switching the language would offer every preset a second time.
     */
    fun isIn(active: List<PracticeEntity>, practice: PresetPractice): Boolean {
        val names = everyName(practice)
        return active.any { it.name in names && it.practiceType == practice.type.name }
    }

    /** The preset practice that has this name, in any language, and this type. */
    fun find(name: String, type: String): PresetPractice? =
        PracticePreset.entries.flatMap { it.practices }.find { it.type.name == type && name in everyName(it) }

    private fun everyName(practice: PresetPractice): List<String> =
        texts.everyLanguage().map { it.get(practice.nameRes) }
}

/**
 * Creates the ticked [PracticePreset]s through [PracticeRepository.create], so their reminders are planned
 * exactly as if they had been added in the editor.
 */
class PresetCreator @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val practiceDao: PracticeDao,
    private val database: AppDatabase,
    private val timeProvider: TimeProvider,
    private val names: PresetNames,
) {
    /** The presets whose every practice is already active, so there is nothing left to add. */
    val present: Flow<Set<PracticePreset>> = practiceDao.observeAll()
        .map { practices ->
            val active = practices.filterNot { it.archived }
            PracticePreset.entries.filter { preset -> preset.practices.all { names.isIn(active, it) } }.toSet()
        }
        .distinctUntilChanged()

    /**
     * Adds what is missing of [presets]. The check and the writes share one transaction, so a double tap
     * cannot create a practice twice, nor a failure half of a preset.
     */
    suspend fun create(presets: Set<PracticePreset>) = database.inTransaction {
        val active = practiceDao.findAllSnapshot().filterNot { it.archived }
        PracticePreset.entries.filter { it in presets }
            .flatMap { it.practices }
            .filterNot { names.isIn(active, it) }
            .forEach { create(it) }
    }

    /**
     * Adds the practice of [PracticePreset.DEFAULT], unless there is one, even an archived one, or it came from
     * another device before, even if it has been deleted since.
     */
    suspend fun createDefault() = database.inTransaction {
        val practice = PracticePreset.DEFAULT.practices.single()
        val syncDao = database.syncDao()
        if (!syncDao.knowsDefaultPractice() && !names.isIn(practiceDao.findAllSnapshot(), practice)) {
            val id = create(practice)
            practiceDao.findById(id)?.let { syncDao.nameDefaultPractice(it) }
        }
    }

    private suspend fun create(practice: PresetPractice): Long = practiceRepository.create(
        practice.toPractice(names.current(practice), timeProvider.now()),
        practice.toSlots(),
    )
}

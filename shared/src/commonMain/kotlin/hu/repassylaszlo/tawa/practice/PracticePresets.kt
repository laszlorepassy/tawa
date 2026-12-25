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
import kotlinx.coroutines.flow.map

private const val LONGER_SITTING_MINUTES = 10
private const val ZAZEN_MINUTES = 25

/** Minutes since midnight for each `HH:mm`. */
private fun times(vararg times: String): List<Int> = times.map { LocalTime.parse(it).get(ChronoField.MINUTE_OF_DAY) }

/** The practice of a [PracticePreset], before it has an id. */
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

/** The practice templates of a new practice: choosing one fills the editor's form, see [PracticeTemplates]. */
enum class PracticePreset(val practice: PresetPractice) {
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

    /** Only done or not done, whenever it suits. */
    MOVEMENT(PresetPractice(Str.preset_movement, PracticeType.UNTIMED, PracticeColor.LIME)),
    AVALOKITESHVARA(
        PresetPractice(Str.preset_avalokiteshvara, PracticeType.COUNT, PracticeColor.SAND, reminders = EVENING),
    ),
    OTHER_MANTRA(
        PresetPractice(Str.preset_other_mantra, PracticeType.COUNT, PracticeColor.SAGE, reminders = EVENING),
    ),
    REFUGE(ngondro(Str.preset_refuge, PracticeColor.CLAY)),
    BODHICITTA(ngondro(Str.preset_bodhicitta, PracticeColor.ROSE)),
    VAJRASATTVA(ngondro(Str.preset_vajrasattva, PracticeColor.TEAL)),
    MANDALA(ngondro(Str.preset_mandala, PracticeColor.OLIVE)),
    GURU_YOGA(ngondro(Str.preset_guru_yoga, PracticeColor.LAVENDER)),
    ;

    companion object {
        val DEFAULT = MOVEMENT
    }
}

/** One of the five foundation practices. Its evening time is switched off, or all five would ring at once. */
private fun ngondro(nameRes: Str, color: PracticeColor) =
    PresetPractice(nameRes, PracticeType.COUNT, color, disabledReminders = EVENING)

/** The names of the presets' practices, which become the user's own text once the practice is created. */
class PresetNames @Inject constructor(private val texts: TextSource) {
    /** In the language the app is shown in. */
    fun current(practice: PresetPractice): String = texts.current().get(practice.nameRes)

    /**
     * A practice still under its preset name and type; a renamed one is the user's own by then. It counts in
     * any language, as the language may have been switched since.
     */
    fun isIn(active: List<PracticeEntity>, practice: PresetPractice): Boolean {
        val names = everyName(practice)
        return active.any { it.name in names && it.practiceType == practice.type.name }
    }

    /** The preset practice that has this name, in any language, and this type. */
    fun find(name: String, type: String): PresetPractice? =
        PracticePreset.entries.map { it.practice }.find { it.type.name == type && name in everyName(it) }

    private fun everyName(practice: PresetPractice): List<String> =
        texts.everyLanguage().map { it.get(practice.nameRes) }
}

/** Creates practices from [PracticePreset]s, with their reminders planned as if they had been added in the editor. */
class PresetCreator @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val practiceDao: PracticeDao,
    private val database: AppDatabase,
    private val timeProvider: TimeProvider,
    private val names: PresetNames,
) {
    /**
     * What earlier versions gave everyone once, and the sync still has to recognise on every device: adds the
     * practice of [PracticePreset.DEFAULT], unless there is one, even an archived one, or it came from
     * another device before, even if it has been deleted since.
     */
    suspend fun createDefault() = database.inTransaction {
        val syncDao = database.syncDao()
        val isThere = names.isIn(practiceDao.findAllSnapshot(), PracticePreset.DEFAULT.practice)
        if (!syncDao.knowsDefaultPractice() && !isThere) {
            val id = create(PracticePreset.DEFAULT)
            practiceDao.findById(id)?.let { syncDao.nameDefaultPractice(it) }
        }
    }

    /** The id of the new practice. */
    suspend fun create(preset: PracticePreset): Long = practiceRepository.create(
        preset.practice.toPractice(names.current(preset.practice), timeProvider.now()),
        preset.practice.toSlots(),
    )
}

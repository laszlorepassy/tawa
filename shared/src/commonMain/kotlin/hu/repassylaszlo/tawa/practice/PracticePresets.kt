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
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalTime

private const val ANY_MINUTES = 30
private const val ZAZEN_MINUTES = 25
private const val SECONDS_PER_MINUTE = 60

/** Minutes since midnight for each `HH:mm`. */
private fun times(vararg times: String): List<Int> =
    times.map { LocalTime.parse(it).toSecondOfDay() / SECONDS_PER_MINUTE }

/** The practice of a [PracticePreset], before it has an id. */
data class PresetPractice(
    val nameRes: Str,
    val type: PracticeType,
    val color: PracticeColor,
    val dailyGoal: Int = 1,
    /** Minutes since midnight. */
    val reminders: List<Int> = emptyList(),
    /** As in [Practice]. */
    val mantraGoal: Int? = null,
    /** How long a sitting is. */
    val timerMinutes: Int = DEFAULT_TIMER_MINUTES,
    /** What earlier versions called it, in every language. */
    val formerNames: List<String> = emptyList(),
    /** What the list of the templates says of it, besides what it fills the form with. */
    val descriptionRes: Str? = null,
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
        mantraGoal = mantraGoal,
    )

    fun toSlots(): List<ReminderSlot> = reminders.sorted().map {
        ReminderSlot(id = 0, practiceId = 0, minuteOfDay = it, enabled = true)
    }
}

/** The evening time of the counted ones that are not of the ngondro. */
private val EVENING = times("20:30")

/** The practice templates of a new practice: choosing one fills the editor's form, see [PracticeTemplates]. */
enum class PracticePreset(val practice: PresetPractice) {
    /** For whatever the user practices, of any tradition. */
    ANY(
        PresetPractice(
            nameRes = Str.preset_any,
            type = PracticeType.TIMED,
            color = PracticeColor.TAN,
            reminders = times("07:00"),
            timerMinutes = ANY_MINUTES,
            descriptionRes = Str.preset_any_supporting,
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
        PresetPractice(
            nameRes = Str.preset_avalokiteshvara,
            type = PracticeType.COUNT,
            color = PracticeColor.SAND,
            reminders = EVENING,
            formerNames = listOf("Avalokiteshvara mantra", "Avalokitésvara mantra", "Avalokitésvara-mantra"),
        ),
    ),
    OTHER_MANTRA(
        PresetPractice(
            nameRes = Str.preset_other_mantra,
            type = PracticeType.COUNT,
            color = PracticeColor.SAGE,
            reminders = EVENING,
            formerNames = listOf("Your mantra", "A mantra, amit gyakorolsz"),
        ),
    ),
    REFUGE(ngondro(Str.preset_refuge, PracticeColor.CLAY)),
    BODHICITTA(ngondro(Str.preset_bodhicitta, PracticeColor.ROSE)),
    VAJRASATTVA(ngondro(Str.preset_vajrasattva, PracticeColor.TEAL)),
    MANDALA(ngondro(Str.preset_mandala, PracticeColor.OLIVE)),
    GURU_YOGA(ngondro(Str.preset_guru_yoga, PracticeColor.LAVENDER)),

    /** Eight sittings through the day. */
    TAWA(
        PresetPractice(
            nameRes = Str.preset_tawa,
            type = PracticeType.TIMED,
            color = PracticeColor.BLUE,
            dailyGoal = 8,
            reminders = times("06:00", "07:25", "09:45", "13:20", "16:00", "18:00", "20:00", "22:00"),
            formerNames = listOf("TAWA"),
        ),
    ),
    ;

    companion object {
        val DEFAULT = MOVEMENT
    }
}

/** How many are said, or done, of each of the five foundation practices. */
internal const val NGONDRO_MANTRAS = 111_111

/** One of the five foundation practices. */
private fun ngondro(nameRes: Str, color: PracticeColor) = PresetPractice(
    nameRes,
    PracticeType.COUNT,
    color,
    reminders = times("20:00"),
    mantraGoal = NGONDRO_MANTRAS,
)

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
        texts.everyLanguage().map { it.get(practice.nameRes) } + practice.formerNames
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

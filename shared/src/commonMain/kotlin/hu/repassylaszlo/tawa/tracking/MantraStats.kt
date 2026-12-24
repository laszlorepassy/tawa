package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.MalaDay
import hu.repassylaszlo.tawa.core.data.dao.MalaPractice
import java.time.LocalDate

/** Mantras on one mala. */
const val MANTRAS_PER_MALA = 108
internal const val MANTRA_STATS_DAYS = 7

data class MantraDay(val date: LocalDate, val malas: Int)

/**
 * One mantra practice on the Mantras screen: [total] whole malas and [looseMantras] of the next one. [days] is the last
 * week, oldest first, today last; [todayExtras] of today's malas were said without a reminder. [history] is the last
 * week and every earlier day with malas, newest first. [balance] is the total before zero is made of a negative one,
 * which is left when days are lowered after the total was set below them, as former versions could. [mantraGoal] is
 * what [mantras] are to reach, if anything.
 */
data class MantraStats(
    val practiceId: Long,
    val name: String,
    val colorArgb: Int,
    val total: Int,
    val days: List<MantraDay>,
    val looseMantras: Int = 0,
    val todayExtras: Int = 0,
    val history: List<MantraDay> = days.asReversed(),
    val balance: Int = total,
    val mantraGoal: Int? = null,
) {
    val mantras: Long get() = total.toLong() * MANTRAS_PER_MALA + looseMantras
    val lastDay: LocalDate get() = days.last().date
    val today: Int get() = days.last().malas
    val week: Int get() = days.sumOf { it.malas }
    val canStepBack: Boolean get() = looseMantras > 0 || todayExtras > 0

    fun malasOn(date: LocalDate): Int = history.find { it.date == date }?.malas ?: 0

    /** What the total becomes when [date] has [malas]. */
    fun totalWith(date: LocalDate, malas: Int): Int = (balance - malasOn(date) + malas).coerceAtLeast(0)
}

/** The total is every recorded mala plus what the owner had before the app; the days are recorded ones only. */
fun mantraStats(practices: List<MalaPractice>, recorded: List<MalaDay>, today: LocalDate): List<MantraStats> {
    val byPractice = recorded.groupBy { it.practiceId }
    return practices.map { practice ->
        val malas = byPractice[practice.id].orEmpty().associateBy { it.date }
        val days = (MANTRA_STATS_DAYS - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            MantraDay(date, malas[date.toString()]?.malas ?: 0)
        }
        val earlier = malas.values.map { MantraDay(LocalDate.parse(it.date), it.malas) }
            .filter { it.malas > 0 && it.date < days.first().date }
        val balance = practice.malaOffset + malas.values.sumOf { it.malas }
        MantraStats(
            practiceId = practice.id,
            name = practice.name,
            colorArgb = practice.colorArgb,
            total = balance.coerceAtLeast(0),
            days = days,
            looseMantras = practice.looseMantras,
            todayExtras = malas[today.toString()]?.extras ?: 0,
            history = days.asReversed() + earlier.sortedByDescending { it.date },
            balance = balance,
            mantraGoal = practice.mantraGoal,
        )
    }
}

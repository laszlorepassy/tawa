package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.MalaDay
import hu.repassylaszlo.tawa.core.data.dao.MalaPractice
import java.time.LocalDate

/** Mantras on one mala. */
const val MANTRAS_PER_MALA = 108
internal const val MANTRA_STATS_DAYS = 7

data class MantraDay(val date: LocalDate, val malas: Int)

/** One mantra practice on the Statistics tab. [days] is the last week, oldest first, today last. */
data class MantraStats(
    val practiceId: Long,
    val name: String,
    val colorArgb: Int,
    val total: Int,
    val days: List<MantraDay>,
) {
    val mantras: Long get() = total.toLong() * MANTRAS_PER_MALA
    val today: Int get() = days.last().malas
    val week: Int get() = days.sumOf { it.malas }
}

/** The total is every recorded mala plus what the owner had before the app; the days are recorded ones only. */
fun mantraStats(practices: List<MalaPractice>, recorded: List<MalaDay>, today: LocalDate): List<MantraStats> {
    val byPractice = recorded.groupBy { it.practiceId }
    return practices.map { practice ->
        val malas = byPractice[practice.id].orEmpty().associate { it.date to it.malas }
        MantraStats(
            practiceId = practice.id,
            name = practice.name,
            colorArgb = practice.colorArgb,
            total = (practice.malaOffset + malas.values.sum()).coerceAtLeast(0),
            days = (MANTRA_STATS_DAYS - 1 downTo 0).map { back ->
                val date = today.minusDays(back.toLong())
                MantraDay(date, malas[date.toString()] ?: 0)
            },
        )
    }
}

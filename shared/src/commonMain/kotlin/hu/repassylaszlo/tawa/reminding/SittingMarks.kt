@file:Suppress("MatchingDeclarationName") // The enum is what the marks are made from.

package hu.repassylaszlo.tawa.reminding

import kotlin.time.Duration.Companion.minutes

/** When the gong sounds during a sitting. The names are stored: see [SittingSetup.intervalGong]. */
enum class IntervalGong(val everyMinutes: Int? = null) {
    OFF,
    HALFWAY,
    EVERY_5(everyMinutes = 5),
    EVERY_10(everyMinutes = 10),
    EVERY_15(everyMinutes = 15),
    EVERY_20(everyMinutes = 20),
    EVERY_30(everyMinutes = 30),
    EVERY_60(everyMinutes = 60),
}

/** When a sitting of [length] minutes that begins at [startAt] is signalled before its end, earliest first. */
internal fun sittingMarks(startAt: Long, length: Int, interval: IntervalGong): List<Long> {
    val whole = length.minutes.inWholeMilliseconds
    val between = when (interval) {
        IntervalGong.OFF -> emptyList()
        IntervalGong.HALFWAY -> listOf(whole / 2)
        else -> {
            val every = checkNotNull(interval.everyMinutes).minutes.inWholeMilliseconds
            (every until whole step every).toList()
        }
    }
    return between.map { startAt + it }
}

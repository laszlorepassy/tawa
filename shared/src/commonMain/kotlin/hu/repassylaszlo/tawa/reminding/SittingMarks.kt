package hu.repassylaszlo.tawa.reminding

import kotlin.time.Duration.Companion.minutes

private const val PREPARATION_STEP = 10
private const val LONGEST_PREPARATION = 30

/** The preparation times to choose from, in seconds; 0 is none. */
val PREPARATION_SECONDS = (0..LONGEST_PREPARATION step PREPARATION_STEP).toList()

/** When the gong sounds during a sitting. The names are stored: see [SittingSettingsStore.intervalGong]. */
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

/**
 * When a sitting of [length] minutes that begins at [startAt] is signalled before its end, earliest first. The start
 * is among them only after a preparation, as it is signalled at once otherwise.
 */
internal fun sittingMarks(startAt: Long, length: Int, interval: IntervalGong, isPrepared: Boolean): List<Long> {
    val whole = length.minutes.inWholeMilliseconds
    val between = when (interval) {
        IntervalGong.OFF -> emptyList()
        IntervalGong.HALFWAY -> listOf(whole / 2)
        else -> {
            val every = checkNotNull(interval.everyMinutes).minutes.inWholeMilliseconds
            (every until whole step every).toList()
        }
    }
    return (if (isPrepared) listOf(startAt) else emptyList()) + between.map { startAt + it }
}

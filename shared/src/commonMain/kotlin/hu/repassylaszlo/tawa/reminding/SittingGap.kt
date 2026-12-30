package hu.repassylaszlo.tawa.reminding

private const val MILLIS_PER_MINUTE = 60_000L

/**
 * How long the page may be gone before a running sitting counts as stopped: a reload or a quick reopen does not stop
 * it.
 */
const val SITTING_GAP_MILLIS = 2 * MILLIS_PER_MINUTE

/** What became of a running sitting whose page went away, see [sittingAfterGap]. */
sealed interface SittingAfterGap {
    /** It goes on as it is: the page came back soon, or the sitting was over at its last sign. */
    data object Resume : SittingAfterGap

    /**
     * It stopped at its last sign, and is recorded as the desktop records a sitting stopped before its end: [kept] is
     * what was sat, whole minutes, and `null` when nothing is to be recorded (a free timer, or under a minute).
     */
    data class EndedAtLastSign(val kept: Sitting?) : SittingAfterGap
}

/**
 * Decides what a running sitting becomes after its page went away. [lastSignMillis] is the last time the page was
 * known to be alive with the sitting running; the time after it was not sat, so the sitting is recorded as it was at
 * that moment and not as its full length. A gap up to [graceMillis] is a reload or a quick reopen, and the sitting
 * goes on.
 */
fun sittingAfterGap(
    running: Sitting,
    lastSignMillis: Long,
    nowMillis: Long,
    graceMillis: Long = SITTING_GAP_MILLIS,
): SittingAfterGap {
    val isBack = nowMillis - lastSignMillis <= graceMillis
    // Its end came before the page went away: it is over, and it is recorded in full as any sitting that ends.
    val isOver = lastSignMillis >= running.endAt
    // A sign from before this sitting began belongs to an earlier one, and says nothing of this one's last moment.
    val startAt = running.endAt - running.minutes * MILLIS_PER_MINUTE
    val isStale = !running.isFree && lastSignMillis < startAt
    return when {
        isBack || isOver || isStale -> SittingAfterGap.Resume
        running.isFree -> SittingAfterGap.EndedAtLastSign(null)
        else -> {
            val left = running.endAt - lastSignMillis
            val sat = ((running.minutes * MILLIS_PER_MINUTE - left) / MILLIS_PER_MINUTE).toInt()
            SittingAfterGap.EndedAtLastSign(if (sat < 1) null else running.copy(minutes = sat, interrupted = true))
        }
    }
}

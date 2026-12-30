package hu.repassylaszlo.tawa.core.ui

import kotlin.math.max

/** The sizes of the text the user can pick, in percent of the size the system asks for. */
object TextSize {
    const val STANDARD = 100

    @Suppress("MagicNumber") // The steps are the values themselves.
    val STEPS = listOf(70, 80, 90, STANDARD, 115, 130, 150, 175, 200)

    /** The largest scale the screens are laid out for. */
    private const val LARGEST_SCALE = 2f

    /** The percent of a stored text, or [STANDARD]. */
    fun of(stored: String?): Int = stored?.toIntOrNull()?.coerceIn(STEPS.first(), STEPS.last()) ?: STANDARD

    /** The next step down, or [percent] itself at the smallest. */
    fun smaller(percent: Int): Int = STEPS.lastOrNull { it < percent } ?: percent

    /** The next step up, or [percent] itself at the largest. */
    fun larger(percent: Int): Int = STEPS.firstOrNull { it > percent } ?: percent

    /**
     * The font scale of the app: the [system]'s own, changed by [percent]. It does not go above [LARGEST_SCALE], unless
     * the system alone asks for more.
     */
    fun fontScale(system: Float, percent: Int): Float =
        (system * percent / STANDARD).coerceAtMost(max(system, LARGEST_SCALE))
}

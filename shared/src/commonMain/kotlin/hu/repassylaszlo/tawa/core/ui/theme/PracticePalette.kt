package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color

/** The standard colours a practice's identity may be. */
enum class PracticeColor(val argb: Int) {
    SAGE(0xFF7FA889.toInt()),
    BLUE(0xFF7D9CC4.toInt()),
    SAND(0xFFC4A77A.toInt()),
    CLAY(0xFFC48A7D.toInt()),
    LAVENDER(0xFFA98BB8.toInt()),

    TEAL(0xFF6FA6A6.toInt()),
    OLIVE(0xFFB5B072.toInt()),
    ROSE(0xFFC2879F.toInt()),
    INDIGO(0xFF8F94C9.toInt()),
    LIME(0xFF9CB87A.toInt()),
    TAN(0xFFB89A80.toInt()),
    GREY(0xFF9AA0A8.toInt()),
}

/** The palette in the order of the grid, which keeps similar hues apart. */
object PracticePalette {
    val ORDERED: List<PracticeColor> = PracticeColor.entries
    val ARGB: List<Int> = ORDERED.map { it.argb }

    /** The colours shown before the picker is expanded; the custom colour is the sixth circle of that row. */
    val VISIBLE: List<PracticeColor> = ORDERED.take(VISIBLE_COUNT)

    /** The colours the expander adds. */
    val COLLAPSED_REMAINDER: List<PracticeColor> = ORDERED.drop(VISIBLE_COUNT)

    /** A new practice's colour. */
    val DEFAULT: Int = PracticeColor.BLUE.argb

    /** Whether [argb] is one of the presets and not a custom colour. */
    fun contains(argb: Int): Boolean = argb in ARGB_SET

    private val ARGB_SET: Set<Int> = ARGB.toSet()
}

private const val VISIBLE_COUNT = 5

val PracticeColor.composeColor: Color
    get() = Color(argb)

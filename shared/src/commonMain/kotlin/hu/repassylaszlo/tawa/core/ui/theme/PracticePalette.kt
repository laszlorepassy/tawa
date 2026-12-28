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
    BLUSH(0xFFD4A7A7.toInt()),
    ROSEWOOD(0xFF9E8282.toInt()),
    BRICK(0xFFA66565.toInt()),
    OAT(0xFFBDB1A6.toInt()),
    UMBER(0xFF8F7357.toInt()),
    LINEN(0xFFA9AD89.toInt()),
    STONE(0xFF848773.toInt()),
    MOSS(0xFF808752.toInt()),
    LEAF(0xFF78C479.toInt()),
    FOREST(0xFF578F58.toInt()),
    AQUA(0xFF73BDAA.toInt()),
    SLATE(0xFF697B80.toInt()),
    PINE(0xFF4E8073.toInt()),
    SKY(0xFF8FB6CC.toInt()),
    DENIM(0xFF697796.toInt()),
    LILAC(0xFFB386DB.toInt()),
    IRIS(0xFF786EB5.toInt()),
    ORCHID(0xFFDB86C6.toInt()),
    PLUM(0xFFA66596.toInt()),
    MAUVE(0xFF8F6D86.toInt()),
}

/** The colours of the picker: a column is a family of hues, and it gets darker downwards. */
object PracticePalette {
    val ROWS: List<List<PracticeColor>> = listOf(
        listOf(
            PracticeColor.BLUSH, PracticeColor.SAND, PracticeColor.OLIVE, PracticeColor.LEAF,
            PracticeColor.AQUA, PracticeColor.SKY, PracticeColor.LILAC, PracticeColor.ORCHID,
        ),
        listOf(
            PracticeColor.CLAY, PracticeColor.TAN, PracticeColor.LINEN, PracticeColor.LIME,
            PracticeColor.TEAL, PracticeColor.GREY, PracticeColor.INDIGO, PracticeColor.ROSE,
        ),
        listOf(
            PracticeColor.ROSEWOOD, PracticeColor.OAT, PracticeColor.STONE, PracticeColor.SAGE,
            PracticeColor.SLATE, PracticeColor.BLUE, PracticeColor.LAVENDER, PracticeColor.PLUM,
        ),
        listOf(
            PracticeColor.BRICK, PracticeColor.UMBER, PracticeColor.MOSS, PracticeColor.FOREST,
            PracticeColor.PINE, PracticeColor.DENIM, PracticeColor.IRIS, PracticeColor.MAUVE,
        ),
    )
    val ORDERED: List<PracticeColor> = ROWS.flatten()
    val ARGB: List<Int> = ORDERED.map { it.argb }

    /** A new practice's colour. */
    val DEFAULT: Int = PracticeColor.BLUE.argb

    /** Whether [argb] is one of the presets and not a colour mixed by an earlier version. */
    fun contains(argb: Int): Boolean = argb in ARGB_SET

    private val ARGB_SET: Set<Int> = ARGB.toSet()
}

val PracticeColor.composeColor: Color
    get() = Color(argb)

package hu.repassylaszlo.tawa.core.ui.theme

import androidx.annotation.StringRes
import hu.repassylaszlo.tawa.R

/** The name a screen reader says for the colour. */
@get:StringRes
val PracticeColor.labelRes: Int
    get() = when (this) {
        PracticeColor.SAGE -> R.string.practice_color_sage
        PracticeColor.BLUE -> R.string.practice_color_blue
        PracticeColor.SAND -> R.string.practice_color_sand
        PracticeColor.CLAY -> R.string.practice_color_clay
        PracticeColor.LAVENDER -> R.string.practice_color_lavender
        PracticeColor.TEAL -> R.string.practice_color_teal
        PracticeColor.OLIVE -> R.string.practice_color_olive
        PracticeColor.ROSE -> R.string.practice_color_rose
        PracticeColor.INDIGO -> R.string.practice_color_indigo
        PracticeColor.LIME -> R.string.practice_color_lime
        PracticeColor.TAN -> R.string.practice_color_tan
        PracticeColor.GREY -> R.string.practice_color_grey
    }

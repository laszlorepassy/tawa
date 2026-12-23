package hu.repassylaszlo.tawa.core.ui.theme

import hu.repassylaszlo.tawa.core.ui.text.Str

/** The name a screen reader says for the colour. */
val PracticeColor.labelRes: Str
    get() = when (this) {
        PracticeColor.SAGE -> Str.practice_color_sage
        PracticeColor.BLUE -> Str.practice_color_blue
        PracticeColor.SAND -> Str.practice_color_sand
        PracticeColor.CLAY -> Str.practice_color_clay
        PracticeColor.LAVENDER -> Str.practice_color_lavender
        PracticeColor.TEAL -> Str.practice_color_teal
        PracticeColor.OLIVE -> Str.practice_color_olive
        PracticeColor.ROSE -> Str.practice_color_rose
        PracticeColor.INDIGO -> Str.practice_color_indigo
        PracticeColor.LIME -> Str.practice_color_lime
        PracticeColor.TAN -> Str.practice_color_tan
        PracticeColor.GREY -> Str.practice_color_grey
    }

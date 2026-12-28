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
        PracticeColor.BLUSH -> Str.practice_color_blush
        PracticeColor.ROSEWOOD -> Str.practice_color_rosewood
        PracticeColor.BRICK -> Str.practice_color_brick
        PracticeColor.OAT -> Str.practice_color_oat
        PracticeColor.UMBER -> Str.practice_color_umber
        PracticeColor.LINEN -> Str.practice_color_linen
        PracticeColor.STONE -> Str.practice_color_stone
        PracticeColor.MOSS -> Str.practice_color_moss
        PracticeColor.LEAF -> Str.practice_color_leaf
        PracticeColor.FOREST -> Str.practice_color_forest
        PracticeColor.AQUA -> Str.practice_color_aqua
        PracticeColor.SLATE -> Str.practice_color_slate
        PracticeColor.PINE -> Str.practice_color_pine
        PracticeColor.SKY -> Str.practice_color_sky
        PracticeColor.DENIM -> Str.practice_color_denim
        PracticeColor.LILAC -> Str.practice_color_lilac
        PracticeColor.IRIS -> Str.practice_color_iris
        PracticeColor.ORCHID -> Str.practice_color_orchid
        PracticeColor.PLUM -> Str.practice_color_plum
        PracticeColor.MAUVE -> Str.practice_color_mauve
    }

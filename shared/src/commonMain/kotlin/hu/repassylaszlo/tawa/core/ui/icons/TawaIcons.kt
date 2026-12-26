package hu.repassylaszlo.tawa.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's thin stroke glyphs: `material-icons-core` has filled ones only. Each is SVG path data on a 24x24 viewport,
 * stroked in black with round caps and joins.
 */
object TawaIcons {
    /** The practice list: three rows with a bullet each. */
    val List: ImageVector by lazy {
        strokeIcon("List", STROKE_REGULAR, "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01")
    }

    /** The page of the screens that have no place in the navigation bar. */
    val More: ImageVector by lazy { strokeIcon("More", STROKE_BEAD, "M5 12h.01M12 12h.01M19 12h.01") }

    /** The Settings screen: a cogwheel with eight teeth. */
    val Gear: ImageVector by lazy {
        strokeIcon(
            "Gear",
            STROKE_REGULAR,
            "M6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M9.8 12a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0" +
                "M12 6V3.5M12 18v2.5M6 12H3.5M18 12h2.5" +
                "M16.24 7.76l1.77 -1.77M7.76 7.76l-1.77 -1.77M16.24 16.24l1.77 1.77M7.76 16.24l-1.77 1.77",
        )
    }

    /** The Timer screen: a clock face with its hands. */
    val Clock: ImageVector by lazy {
        strokeIcon("Clock", STROKE_REGULAR, "M4 12a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M12 7.5V12l3 2")
    }

    /** The Mantras screen: a mala of ten beads. */
    val Beads: ImageVector by lazy {
        strokeIcon(
            "Beads",
            STROKE_BEAD,
            "M12 4h.01M16.7 5.5h.01M19.6 9.5h.01M19.6 14.5h.01M16.7 18.5h.01" +
                "M12 20h.01M7.3 18.5h.01M4.4 14.5h.01M4.4 9.5h.01M7.3 5.5h.01",
        )
    }

    /** The Statistics screen: three bars on a line. */
    val Bars: ImageVector by lazy {
        strokeIcon("Bars", STROKE_REGULAR, "M4 20h16M7 16.5v-5M12 16.5v-11M17 16.5v-8")
    }

    /** The Export screen: an arrow out of a tray. */
    val Export: ImageVector by lazy {
        strokeIcon("Export", STROKE_REGULAR, "M12 15V4M8 8l4-4 4 4M5 14v5.5h14V14")
    }

    /** The Sync screen: two arrows after each other in a circle. */
    val Sync: ImageVector by lazy {
        strokeIcon(
            "Sync",
            STROKE_REGULAR,
            "M4.5 11a7.7 7.7 0 0 1 14-3.5M19 3.5v4.5h-4.5M19.5 13a7.7 7.7 0 0 1-14 3.5M5 20.5V16h4.5",
        )
    }

    /** Thanks for the app: a bitten cookie. */
    val Cookie: ImageVector by lazy {
        strokeIcon(
            "Cookie",
            STROKE_REGULAR,
            "M12 3a9 9 0 1 0 9 9a3.5 3.5 0 0 1-4.5-4.5a3.5 3.5 0 0 1-4.5-4.5z" +
                "M8.5 10.5h.01M9 15.5h.01M14 16h.01M13 11.5h.01",
        )
    }

    /** The About screen. */
    val Info: ImageVector by lazy {
        strokeIcon("Info", STROKE_REGULAR, "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 11v5.5M12 7.5h.01")
    }

    /** How to use the screen. */
    val Help: ImageVector by lazy {
        strokeIcon(
            "Help",
            STROKE_REGULAR,
            "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M9.5 9.5a2.5 2.5 0 1 1 3.6 2.25c-.7.35-1.1.9-1.1 1.75M12 16.5h.01",
        )
    }

    /** Starts the countdown of a reminder time. */
    val Play: ImageVector by lazy { strokeIcon("Play", STROKE_MEDIUM, "M8 6l10 6-10 6z") }

    /** "Yes" and the completed glyph. */
    val Check: ImageVector by lazy { strokeIcon("Check", STROKE_HEAVY, "M5 12.5l4.5 4.5L19 7.5") }

    /** Closing a screen. */
    val Close: ImageVector by lazy { strokeIcon("Close", STROKE_MEDIUM, "M7 7l10 10M17 7L7 17") }

    /** Keep this: a floppy disk. */
    val Save: ImageVector by lazy {
        strokeIcon("Save", STROKE_REGULAR, "M5 5h11l3 3v11H5zM8.5 5v4h6V5M8.5 19v-5.5h7V19")
    }

    /** Delete this: a dustbin. */
    val Bin: ImageVector by lazy {
        strokeIcon("Bin", STROKE_REGULAR, "M5 7h14M9.5 7V4.5h5V7M7 7l.8 12.5h8.4L17 7M10.5 10.5v5.5M13.5 10.5v5.5")
    }

    /** A pencil: change this. */
    val Pencil: ImageVector by lazy { strokeIcon("Pencil", STROKE_REGULAR, "M5 19l1-4L16 5l3 3L9 18zM14 7l3 3") }

    /** How a sitting is signalled. */
    val Bell: ImageVector by lazy {
        strokeIcon("Bell", STROKE_REGULAR, "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15l1.5 -1.5zM10 20.5h4")
    }

    /** A sound: a loudspeaker with two waves. */
    val Sound: ImageVector by lazy {
        strokeIcon(
            "Sound",
            STROKE_REGULAR,
            "M4.5 10v4h3l4 3.5v-11l-4 3.5zM15 9.5a3.5 3.5 0 0 1 0 5M17.5 7a7 7 0 0 1 0 10",
        )
    }

    /** A gong hanging from its frame. */
    val Gong: ImageVector by lazy {
        strokeIcon("Gong", STROKE_REGULAR, "M4.5 4h15M8 4v4.5M16 4v4.5M6 14a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M12 14h.01")
    }

    /** The text before a sitting: an open book. */
    val Book: ImageVector by lazy {
        strokeIcon(
            "Book",
            STROKE_REGULAR,
            "M12 7c-2 -1.5 -5 -2 -8 -2v13c3 0 6 .5 8 2c2 -1.5 5 -2 8 -2v-13c-3 0 -6 .5 -8 2zM12 7v13",
        )
    }

    /** The dedication: a heart. */
    val Heart: ImageVector by lazy {
        strokeIcon(
            "Heart",
            STROKE_REGULAR,
            "M12 20c-5 -4 -8 -7 -8 -10.5a4.2 4.2 0 0 1 8 -1.5a4.2 4.2 0 0 1 8 1.5c0 3.5 -3 6.5 -8 10.5z",
        )
    }

    /** Do Not Disturb. */
    val Moon: ImageVector by lazy {
        strokeIcon("Moon", STROKE_REGULAR, "M19.5 14.5a8 8 0 1 1 -10 -10a6.5 6.5 0 0 0 10 10z")
    }

    val Pause: ImageVector by lazy { strokeIcon("Pause", STROKE_HEAVY, "M9 6v12M15 6v12") }

    /** The multi-reminder expander; the caller rotates it half a turn while expanded. */
    val ChevronDown: ImageVector by lazy { strokeIcon("ChevronDown", STROKE_REGULAR, "M6 9l6 6 6-6") }

    /** Moves a mantra up, as [ChevronDown] moves it down. */
    val ChevronUp: ImageVector by lazy { strokeIcon("ChevronUp", STROKE_REGULAR, "M6 15l6-6 6 6") }

    /** Previous day. Auto-mirrored, so it points "back" in a right-to-left layout too. */
    val ChevronStart: ImageVector by lazy {
        strokeIcon("ChevronStart", STROKE_REGULAR, "M15 6l-6 6 6 6", autoMirror = true)
    }

    /** Next day. Auto-mirrored, like [ChevronStart]. */
    val ChevronEnd: ImageVector by lazy {
        strokeIcon("ChevronEnd", STROKE_REGULAR, "M9 6l6 6-6 6", autoMirror = true)
    }
}

private const val VIEWPORT = 24f
private const val STROKE_REGULAR = 1.6f
private const val STROKE_MEDIUM = 1.8f
private const val STROKE_HEAVY = 2f
private const val STROKE_BEAD = 3.2f

private fun strokeIcon(
    name: String,
    strokeWidth: Float,
    pathData: String,
    autoMirror: Boolean = false,
): ImageVector = ImageVector.Builder(
    name = "Tawa.$name",
    defaultWidth = VIEWPORT.dp,
    defaultHeight = VIEWPORT.dp,
    viewportWidth = VIEWPORT,
    viewportHeight = VIEWPORT,
    autoMirror = autoMirror,
).addPath(
    pathData = addPathNodes(pathData),
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = strokeWidth,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
).build()

package hu.repassylaszlo.tawa.core.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons

/** The app's home screens, in the order of the bottom bar. */
enum class MainTab(@param:StringRes val label: Int, val icon: ImageVector) {
    REMINDERS(R.string.tab_reminders, TawaIcons.List),
    TIMER(R.string.tab_timer, TawaIcons.Clock),
    STATISTICS(R.string.tab_statistics, TawaIcons.Bars),
    SETTINGS(R.string.tab_settings, TawaIcons.Gear),
}

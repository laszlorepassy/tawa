package hu.repassylaszlo.tawa.core.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons

/** The app's main screens, in the order of the menu. The names are stored: see `ReminderSettingsStore.lastScreen`. */
enum class MainScreen(@param:StringRes val label: Int, val icon: ImageVector) {
    REMINDERS(R.string.menu_reminders, TawaIcons.List),
    TIMER(R.string.menu_timer, TawaIcons.Clock),
    MANTRAS(R.string.menu_mantras, TawaIcons.Beads),
    STATISTICS(R.string.menu_statistics, TawaIcons.Bars),
    SETTINGS(R.string.menu_settings, TawaIcons.Gear),
}

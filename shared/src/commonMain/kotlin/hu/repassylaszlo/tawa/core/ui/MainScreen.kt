package hu.repassylaszlo.tawa.core.ui

import androidx.compose.ui.graphics.vector.ImageVector
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str

/**
 * The app's main screens, in the order of the navigation. The names are stored: see
 * `ReminderSettingsStore.lastScreen`.
 */
enum class MainScreen(val label: Str, val icon: ImageVector) {
    REMINDERS(Str.menu_reminders, TawaIcons.List),
    TIMER(Str.menu_timer, TawaIcons.Clock),
    MANTRAS(Str.menu_mantras, TawaIcons.Beads),
    STATISTICS(Str.menu_statistics, TawaIcons.Bars),
    EXPORT(Str.export_title, TawaIcons.Export),
    SYNC(Str.sync_title, TawaIcons.Sync),
    SETTINGS(Str.menu_settings, TawaIcons.Gear),
    ABOUT(Str.menu_about, TawaIcons.Info),
    ;

    /** Opened from the page "More", and not from the navigation bar itself. */
    val isUnderMore: Boolean get() = this >= STATISTICS
}

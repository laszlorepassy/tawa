package hu.repassylaszlo.tawa.reminding

import androidx.compose.ui.graphics.vector.ImageVector
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str

/** The icons under the ring of the timer. */
enum class QuickSetting(val label: Str, val icon: ImageVector) {
    SIGNAL(Str.sitting_settings_signal, TawaIcons.Bell),
    TEXTS(Str.timer_quick_texts, TawaIcons.Book),
}

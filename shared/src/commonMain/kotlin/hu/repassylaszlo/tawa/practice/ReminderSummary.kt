package hu.repassylaszlo.tawa.practice

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.domain.model.ReminderSlot

/**
 * The practice-list row's subtitle: the reminder's time, or how many there are. Only enabled ones count, and
 * without any there is no subtitle.
 */
@Composable
fun ReminderSummary(slots: List<ReminderSlot>) {
    val enabled = slots.filter { it.enabled }
    if (enabled.isEmpty()) return
    val text = enabled.singleOrNull()?.let { rememberTimeOfDayFormat().format(it.minuteOfDay) }
        ?: pluralStringResource(Plural.practice_list_summary_reminder_count, enabled.size, enabled.size)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.text.NameLength
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.nameOfDay
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

private val BAR_MAX_HEIGHT = 48.dp
private val BAR_MIN_HEIGHT = 2.dp

/** One bar per day, as high as its malas against the fullest day, with the number above it. */
@Composable
fun MantraWeek(days: List<MantraDay>, colorArgb: Int) {
    val locale = appLocale()
    val most = days.maxOf { it.malas }.coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            val name = nameOfDay(day.date.dayOfWeek, NameLength.SHORT, locale)
            val spoken = "$name, " + pluralStringResource(Plural.mantras_malas, day.malas, day.malas.toString())
            Column(
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DayText(day.malas.toString())
                val empty = MaterialTheme.colorScheme.surfaceContainerHighest
                val color = if (day.malas > 0) practiceColor(colorArgb) else empty
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((BAR_MAX_HEIGHT * day.malas / most).coerceAtLeast(BAR_MIN_HEIGHT))
                        .background(color),
                )
                DayText(name)
            }
        }
    }
}

@Composable
private fun DayText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

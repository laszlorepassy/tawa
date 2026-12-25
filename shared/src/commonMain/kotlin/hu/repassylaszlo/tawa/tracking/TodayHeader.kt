package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.repassylaszlo.tawa.core.ui.LocalOpenMenu
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.component.ProgressLine
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.LocalDate

/** The header's icons, inside their 44dp buttons. */
private val HEADER_ICON_SIZE = 22.dp

private val CHEVRON_ICON_SIZE = 20.dp

/** The height the date line reports: the touch targets of its chevrons overlap the gaps above and below. */
private val DATE_LINE_HEIGHT = 24.dp

private val DATE_LINE_FONT_SIZE = 15.sp

/** The header's actions. */
data class TodayHeaderActions(
    val onManagePractices: () -> Unit,
    val onPreviousDay: () -> Unit,
    val onNextDay: () -> Unit,
    val onToday: () -> Unit,
    val onAddPractice: () -> Unit,
    val onOpenPresets: () -> Unit,
    /** `null` where the reminders have no settings of their own. */
    val onOpenSettings: (() -> Unit)? = null,
)

/**
 * Today's header: the title between the icons of the menu, the practice list and the three dots, then the date, the
 * count of settled practices and its bar.
 */
@Composable
fun TodayHeader(date: LocalDate, isPastDay: Boolean, progress: TodayProgress, actions: TodayHeaderActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = Spacing.lg, bottom = Spacing.sm),
    ) {
        Row(
            // The icons line up with the margin, not their touch targets.
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            HeaderIconButton(TawaIcons.Menu, stringResource(Str.menu_open), LocalOpenMenu.current)
            Text(
                stringResource(Str.today_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (isPastDay) {
                TextButton(onClick = actions.onToday) { Text(stringResource(Str.today_back_to_today)) }
            }
            HeaderIconButton(TawaIcons.List, stringResource(Str.today_manage_practices), actions.onManagePractices)
            TodayMoreButton(isPastDay, actions)
        }
        DateLine(date, isPastDay, actions)
        if (progress.total > 0) {
            Text(
                pluralStringResource(Plural.today_progress, progress.total, progress.answered, progress.total),
                modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            )
            ProgressLine(
                fraction = progress.fraction,
                modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.xs),
            )
        }
    }
}

/** A new practice starts today, so a past day only has the settings here. */
@Composable
private fun TodayMoreButton(isPastDay: Boolean, actions: TodayHeaderActions) {
    val items = buildList {
        if (!isPastDay) {
            add(MoreItem(stringResource(Str.today_add_practice), onClick = actions.onAddPractice))
            add(MoreItem(stringResource(Str.presets_title), onClick = actions.onOpenPresets))
        }
        actions.onOpenSettings?.let { add(MoreItem(stringResource(Str.today_reminder_settings), onClick = it)) }
    }
    if (items.isEmpty()) return
    MoreButton(items, modifier = Modifier.size(Dimens.CompactIconButton), iconSize = HEADER_ICON_SIZE)
}

@Composable
private fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(Dimens.CompactIconButton)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(HEADER_ICON_SIZE))
    }
}

@Composable
private fun DateLine(date: LocalDate, isPastDay: Boolean, actions: TodayHeaderActions) {
    val locale = appLocale()
    val formatter = remember(locale) {
        localizedDateFormat("EEEEdMMMM", locale)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            formatter.format(date).replaceFirstChar { it.titlecase(locale) },
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = DATE_LINE_FONT_SIZE),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        DayChevron(TawaIcons.ChevronStart, stringResource(Str.today_previous_day), actions.onPreviousDay)
        if (isPastDay) {
            DayChevron(TawaIcons.ChevronEnd, stringResource(Str.today_next_day), actions.onNextDay)
        }
    }
}

@Composable
private fun DayChevron(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.reportCompactHeight(DATE_LINE_HEIGHT).size(Dimens.CompactIconButton),
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CHEVRON_ICON_SIZE),
        )
    }
}

private fun Modifier.reportCompactHeight(paintedHeight: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val reportedHeight = paintedHeight.roundToPx()
    layout(placeable.width, reportedHeight) {
        placeable.place(0, (reportedHeight - placeable.height) / 2)
    }
}

@Composable
fun TodayPastDayEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(Str.today_empty_past), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

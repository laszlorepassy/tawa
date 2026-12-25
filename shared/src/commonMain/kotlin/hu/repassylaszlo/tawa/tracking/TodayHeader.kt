package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** The three dots, inside their 44dp button. */
private val HEADER_ICON_SIZE = 22.dp

private val CHEVRON_ICON_SIZE = 24.dp

private val DATE_FONT_SIZE = 20.sp

/** The header's actions. */
data class TodayHeaderActions(
    val onManagePractices: () -> Unit,
    val onPreviousDay: () -> Unit,
    val onNextDay: () -> Unit,
    val onToday: () -> Unit,
    val onAddPractice: () -> Unit,
)

/**
 * Today's header: the title and the three dots, then the day and the way to the others, the count of settled
 * practices and its bar.
 */
@Composable
fun TodayHeader(
    date: LocalDate,
    isPastDay: Boolean,
    progress: TodayProgress,
    actions: TodayHeaderActions,
    reminders: ReminderControls? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = Spacing.lg, bottom = Spacing.sm),
    ) {
        Row(
            // The icon lines up with the margin, not its touch target.
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                stringResource(Str.menu_reminders),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TodayMoreButton(isPastDay, actions, reminders)
        }
        reminders?.let { PausedBar(it) }
        DayNavigation(date, isPastDay, actions)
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

/**
 * The practices, and the switches of the [reminders] where they have any: then all of it is in a sheet. A new practice
 * starts today, so a past day has none here.
 */
@Composable
private fun TodayMoreButton(isPastDay: Boolean, actions: TodayHeaderActions, reminders: ReminderControls?) {
    val items = buildList {
        add(MoreItem(stringResource(Str.today_manage_practices), onClick = actions.onManagePractices))
        if (!isPastDay) {
            add(MoreItem(stringResource(Str.today_add_practice), onClick = actions.onAddPractice))
        }
    }
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
    val sheet = MoreItem(stringResource(Str.practice_list_more_options)) { isSheetOpen = true }
    MoreButton(
        if (reminders == null) items else listOf(sheet),
        modifier = Modifier.size(Dimens.CompactIconButton),
        iconSize = HEADER_ICON_SIZE,
    )
    if (reminders != null && isSheetOpen) ReminderSheet(reminders, items) { isSheetOpen = false }
}

/** The day in the middle, between its arrows, which stay at the two edges whatever is between them. */
@Composable
private fun DayNavigation(date: LocalDate, isPastDay: Boolean, actions: TodayHeaderActions) {
    val locale = appLocale()
    val formatter = remember(locale) {
        localizedDateFormat("EEEEdMMMM", locale)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.xs)) {
        DayChevron(TawaIcons.ChevronStart, stringResource(Str.today_previous_day), actions.onPreviousDay)
        CentredWithAside(
            modifier = Modifier.weight(1f),
            aside = {
                if (isPastDay) {
                    TextButton(onClick = actions.onToday) {
                        Text(stringResource(Str.today_back_to_today), fontSize = DATE_FONT_SIZE)
                    }
                }
            },
        ) {
            Text(
                formatter.format(date).replaceFirstChar { it.titlecase(locale) },
                modifier = Modifier.heightIn(min = Dimens.CompactIconButton).wrapContentHeight(),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = DATE_FONT_SIZE),
                textAlign = TextAlign.Center,
            )
        }
        // Today has none after it, but the place of its arrow is kept.
        DayChevron(TawaIcons.ChevronEnd, stringResource(Str.today_next_day), actions.onNextDay, isPastDay)
    }
}

/** [content] stays in the middle; [aside] is to the right of it, or below it where there is no room for that. */
@Composable
private fun CentredWithAside(modifier: Modifier, aside: @Composable () -> Unit, content: @Composable () -> Unit) =
    Layout(listOf(content, aside), modifier) { (contents, asides), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val main = contents.single().measure(loose)
        val extra = asides.singleOrNull()?.measure(loose)
        val width = constraints.maxWidth
        val left = (width - main.width) / 2
        val fits = extra == null || extra.width <= left
        layout(width, main.height + if (fits) 0 else checkNotNull(extra).height) {
            main.placeRelative(left, 0)
            if (fits) {
                extra?.placeRelative(left + main.width, (main.height - extra.height) / 2)
            } else {
                extra?.placeRelative((width - extra.width) / 2, main.height)
            }
        }
    }

@Composable
private fun DayChevron(icon: ImageVector, description: String, onClick: () -> Unit, isEnabled: Boolean = true) {
    IconButton(onClick = onClick, modifier = Modifier.size(Dimens.CompactIconButton), enabled = isEnabled) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(CHEVRON_ICON_SIZE))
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

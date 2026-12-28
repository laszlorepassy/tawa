package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.DateWriter
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.datetime.LocalDate

/** The three dots, inside their 44dp button. */
private val HEADER_ICON_SIZE = 22.dp

private val CHEVRON_ICON_SIZE = 24.dp

private val DATE_FONT_SIZE = 20.sp

private val TODAY_BUTTON_PADDING = PaddingValues(horizontal = 12.dp)

/** Narrow, so the button fits beside the day on a phone as well. */
private val TODAY_CAPTION_WIDTH = 72.dp

/** The header's actions. */
data class TodayHeaderActions(
    val onPreviousDay: () -> Unit,
    val onNextDay: () -> Unit,
    val onToday: () -> Unit,
)

/** Today's header: the title and the three dots, then the day and the way to the others. */
@Composable
fun TodayHeader(
    date: LocalDate,
    isPastDay: Boolean,
    actions: TodayHeaderActions,
    reminders: ReminderControls? = null,
    onAddReminder: () -> Unit = {},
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
            if (reminders != null) TodayMoreButton(reminders, onAddReminder)
        }
        reminders?.let { PausedBar(it) }
        DayNavigation(date, isPastDay, actions)
    }
}

/** A new reminder, and the pause and the sound of the [reminders]. */
@Composable
private fun TodayMoreButton(reminders: ReminderControls, onAddReminder: () -> Unit) {
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
    MoreButton(
        listOf(
            MoreItem(stringResource(Str.today_add_reminder), onClick = onAddReminder),
            MoreItem(stringResource(Str.today_more)) { isSheetOpen = true },
        ),
        modifier = Modifier.size(Dimens.CompactIconButton),
        iconSize = HEADER_ICON_SIZE,
    )
    if (isSheetOpen) ReminderSheet(reminders) { isSheetOpen = false }
}

/**
 * [date] as [formatter] writes it. Hungarian writes the short name of a day small and with a full stop,
 * "dec. 26., szo.", but its locale data has "Szo".
 */
internal fun dayLabel(date: LocalDate, formatter: DateWriter, locale: AppLocale): String {
    val label = formatter.format(date)
    return if (locale.language == "hu") label.lowercase().trimEnd('.') + "." else label
}

/** The day in the middle, between its arrows, which stay at the two edges whatever is between them. */
@Composable
private fun DayNavigation(date: LocalDate, isPastDay: Boolean, actions: TodayHeaderActions) {
    val locale = appLocale()
    val formatter = remember(locale) {
        localizedDateFormat("EEEdMMM", locale)
    }
    // Everything hangs from the top, so the arrows do not move when the button under its caption appears.
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.xs)) {
        DayChevron(TawaIcons.ChevronStart, stringResource(Str.today_previous_day), actions.onPreviousDay)
        CentredWithAside(
            modifier = Modifier.weight(1f),
            aside = {
                if (isPastDay) BackToToday(actions.onToday)
            },
        ) {
            Text(
                dayLabel(date, formatter, locale),
                modifier = Modifier.heightIn(min = Dimens.CompactIconButton).wrapContentHeight(),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = DATE_FONT_SIZE),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        // Today has none after it, but the place of its arrow is kept.
        DayChevron(TawaIcons.ChevronEnd, stringResource(Str.today_next_day), actions.onNextDay, isPastDay)
    }
}

/** A small button, and under it what pressing it does, so it is not read as the name of the day shown. */
@Composable
private fun BackToToday(onClick: () -> Unit) = Column(
    modifier = Modifier.padding(start = Spacing.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    FilledTonalButton(onClick = onClick, contentPadding = TODAY_BUTTON_PADDING) {
        Text(stringResource(Str.today_back_to_today), maxLines = 1)
    }
    Text(
        stringResource(Str.today_back_to_today_caption),
        modifier = Modifier.widthIn(max = TODAY_CAPTION_WIDTH),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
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
        val height = if (fits) maxOf(main.height, extra?.height ?: 0) else main.height + checkNotNull(extra).height
        layout(width, height) {
            main.placeRelative(left, 0)
            if (fits) {
                extra?.placeRelative(left + main.width, 0)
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

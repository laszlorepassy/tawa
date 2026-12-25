package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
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
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.LocalDate

/** The malas of one mantra day by day, newest first; a tap on a day changes its number. */
@Composable
fun MantraDaysScreen(mantra: MantraStats, onSetDay: (LocalDate, Int) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var changing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val locale = appLocale()
    val dates = remember(locale) { localizedDateFormat("yMMMMEEEEd", locale) }
    val nameOf: (LocalDate) -> String = { day -> dates.format(day).replaceFirstChar { it.titlecase(locale) } }
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(mantra.name) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(Spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MantraWeek(mantra.days, mantra.colorArgb)
                    Detail("${stringResource(Str.practice_week)}: ${malasText(mantra.week)}")
                }
                SettingsRowDivider()
            }
            items(mantra.history, key = { it.date.toString() }) { day ->
                SettingsNavigationRow(
                    title = nameOf(day.date),
                    subtitle = pluralStringResource(Plural.markdown_malas, day.malas, day.malas),
                    onClick = { changing = day.date },
                )
                SettingsRowDivider()
            }
        }
    }
    changing?.let { date ->
        MalasOfDayDialog(
            day = nameOf(date),
            current = mantra.history.find { it.date == date }?.malas ?: 0,
            onConfirm = {
                changing = null
                onSetDay(date, it)
            },
            onDismiss = { changing = null },
        )
    }
}

/** Asks how many malas a day had in all. Zero is a valid answer. */
@Composable
internal fun MalasOfDayDialog(day: String, current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    val malas = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day) },
        text = { MalaCountField(text, onText = { text = it }, onDone = { malas?.let(onConfirm) }) },
        confirmButton = {
            TextButton(onClick = { malas?.let(onConfirm) }, enabled = malas != null) {
                Text(stringResource(Str.mala_count_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

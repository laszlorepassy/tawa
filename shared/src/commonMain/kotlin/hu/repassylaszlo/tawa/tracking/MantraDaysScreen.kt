package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
                title = {
                    Column {
                        Text(stringResource(Str.mantras_days))
                        Detail(mantra.name)
                    }
                },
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
        ChangeMalasDialog(
            mantra = mantra,
            onConfirm = { day, malas ->
                changing = null
                onSetDay(day, malas)
            },
            onDismiss = { changing = null },
            initial = date,
        )
    }
}

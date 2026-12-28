package hu.repassylaszlo.tawa.tracking

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.FactsCard
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

private const val EARLIER_RECORDS = 3
private const val RECORDS_AT_FIRST = 5

/** A [MalaRecord] as the page shows it: [recordedOn] only if not today, and [day] only if it was for another day. */
data class ShownMalaRecord(
    val at: LocalDateTime,
    val recordedOn: LocalDate?,
    val day: LocalDate?,
    val malas: Int,
    val isFromSync: Boolean,
)

/** The newest first: those recorded [today], or the last few if there is none. */
fun List<MalaRecord>.shownOn(today: LocalDate, timeOf: (Long) -> LocalDateTime): List<ShownMalaRecord> {
    val shown = asReversed().map { record ->
        val at = timeOf(record.atEpochMs)
        ShownMalaRecord(
            at = at,
            recordedOn = at.date.takeIf { it != today },
            day = record.date?.let(LocalDate::parse)?.takeIf { it != at.date },
            malas = record.malas,
            isFromSync = record.isFromSync,
        )
    }
    return shown.filter { it.recordedOn == null }.ifEmpty { shown.take(EARLIER_RECORDS) }
}

/** When the malas of [practiceId] were recorded, nothing while none is known. */
@Composable
fun MalaRecordsCard(practiceId: Long, viewModel: MantrasViewModel) {
    val records by remember(practiceId) { viewModel.records(practiceId) }.collectAsState(emptyList())
    var isOpen by rememberSaveable(practiceId) { mutableStateOf(false) }
    var isWhole by rememberSaveable(practiceId) { mutableStateOf(false) }
    if (records.isEmpty()) return
    val shown = when {
        !isOpen -> emptyList()
        isWhole -> records
        else -> records.take(RECORDS_AT_FIRST)
    }
    FactsCard(
        shown.map { timeText(it) to amountText(it) },
        title = stringResource(Str.mala_records),
        onTitleClick = { isOpen = !isOpen },
        isOpen = isOpen,
    ) {
        if (isOpen && shown.size < records.size) {
            TextButton(onClick = { isWhole = true }) { Text(stringResource(Str.mala_records_all, records.size)) }
        }
    }
}

@Composable
private fun timeText(record: ShownMalaRecord): String {
    val time = rememberTimeOfDayFormat().format(record.at.time)
    return record.recordedOn?.let { "${localizedDateFormat("MMMd", appLocale()).format(it)} $time" } ?: time
}

/** "1 mala", "−1 mala, for December 22" or "2 malas, from another device". */
@Composable
private fun amountText(record: ShownMalaRecord): String {
    val malas = malasText(abs(record.malas))
    var text = if (record.malas < 0) "−$malas" else malas
    record.day?.let {
        text = stringResource(Str.mala_record_of_day, text, localizedDateFormat("MMMMd", appLocale()).format(it))
    }
    return if (record.isFromSync) stringResource(Str.mala_record_synced, text) else text
}

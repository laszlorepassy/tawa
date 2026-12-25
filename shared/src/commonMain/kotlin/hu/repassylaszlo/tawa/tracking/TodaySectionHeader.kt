package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

private fun TodaySectionKind.titleRes(isPastDay: Boolean): Str = when (this) {
    TodaySectionKind.NOW -> if (isPastDay) Str.today_section_unanswered else Str.today_section_now
    TodaySectionKind.LATER -> Str.today_section_later
    TodaySectionKind.DONE -> Str.today_section_done
}

@Composable
fun TodaySectionHeader(kind: TodaySectionKind, isPastDay: Boolean) {
    SectionHeader(stringResource(kind.titleRes(isPastDay)))
}


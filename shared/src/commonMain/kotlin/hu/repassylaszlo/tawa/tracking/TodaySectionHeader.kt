package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

private fun TodaySectionKind.titleRes(): Str = when (this) {
    TodaySectionKind.NOW -> Str.today_section_now
    TodaySectionKind.LATER -> Str.today_section_later
    TodaySectionKind.DONE -> Str.today_section_done
}

@Composable
fun TodaySectionHeader(kind: TodaySectionKind) {
    SectionHeader(stringResource(kind.titleRes()), startInset = ROW_CONTENT_INSET)
}


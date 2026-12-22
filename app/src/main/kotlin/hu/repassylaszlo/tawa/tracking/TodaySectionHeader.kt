package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader

private fun TodaySectionKind.titleRes(): Int = when (this) {
    TodaySectionKind.NOW -> R.string.today_section_now
    TodaySectionKind.LATER -> R.string.today_section_later
    TodaySectionKind.DONE -> R.string.today_section_done
}

@Composable
internal fun TodaySectionHeader(kind: TodaySectionKind) {
    SectionHeader(stringResource(kind.titleRes()), startInset = ROW_CONTENT_INSET)
}


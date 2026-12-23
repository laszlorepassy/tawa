package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.domain.model.EntryStatus

@Composable
fun AnsweredStatusRow(status: EntryStatus, modifier: Modifier = Modifier) {
    val description = stringResource(slotStatusLabel(status))
    StatusGlyph(status, modifier = modifier.semantics { contentDescription = description })
}

@Composable
private fun StatusGlyph(status: EntryStatus, modifier: Modifier = Modifier) {
    when (status) {
        EntryStatus.COMPLETED -> Icon(
            imageVector = TawaIcons.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.size(Dimens.StatusGlyph),
        )
        // A "No" is an answer, not a failure: the same quiet dash as a skip, never a cross.
        EntryStatus.MISSED, EntryStatus.SKIPPED -> SkippedDash(modifier)
        // Not reached: this row is only drawn for an answered time.
        EntryStatus.UNKNOWN -> Unit
    }
}

/** Nothing done at this time: a short dash in the square the tick would take. */
@Composable
private fun SkippedDash(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(Dimens.StatusGlyph), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(Dimens.StatusGlyphDashWidth)
                .height(Dimens.StatusGlyphDashHeight)
                .background(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(Dimens.StatusGlyphDashHeight / 2),
                ),
        )
    }
}

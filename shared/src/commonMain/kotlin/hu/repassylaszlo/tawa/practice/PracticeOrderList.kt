package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice

/** The practices with arrows to move them; [onArrange] gets their ids in the new order. */
@Composable
fun PracticeOrderList(practices: List<Practice>, onArrange: (List<Long>) -> Unit) {
    val ids = practices.map { it.id }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.sm)) {
        items(practices, key = { it.id }) { practice ->
            val place = ids.indexOf(practice.id)
            val moveTo: (Int) -> Unit = { target ->
                onArrange(ids.toMutableList().apply { add(target, removeAt(place)) })
            }
            Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                PracticeDot(practice.colorArgb)
                Text(
                    text = practice.name,
                    modifier = Modifier.weight(1f).padding(start = Spacing.md),
                    style = MaterialTheme.typography.bodyLarge,
                )
                IconButton(onClick = { moveTo(place - 1) }, enabled = place > 0) {
                    Icon(TawaIcons.ChevronUp, stringResource(Str.practice_move_up, practice.name))
                }
                IconButton(onClick = { moveTo(place + 1) }, enabled = place < ids.lastIndex) {
                    Icon(TawaIcons.ChevronDown, stringResource(Str.practice_move_down, practice.name))
                }
            }
        }
    }
}

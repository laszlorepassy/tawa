package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

private val MORE_ICON_SIZE = 24.dp

/** One thing behind the three dots. */
class MoreItem(val label: String, val isDestructive: Boolean = false, val onClick: () -> Unit)

/**
 * The three dots, the same on every screen and row that has something behind them. A single item opens at once, without
 * a menu, and then the button is called what the item is.
 */
@Composable
fun MoreButton(items: List<MoreItem>, modifier: Modifier = Modifier, iconSize: Dp = MORE_ICON_SIZE) {
    var expanded by remember { mutableStateOf(false) }
    val single = items.singleOrNull()
    Box {
        IconButton(onClick = { if (single != null) single.onClick() else expanded = true }, modifier = modifier) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = single?.label ?: stringResource(Str.practice_list_more_options),
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                MoreMenuItem(item) {
                    expanded = false
                    item.onClick()
                }
            }
        }
    }
}

@Composable
private fun MoreMenuItem(item: MoreItem, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = { Text(item.label, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        colors = MenuDefaults.itemColors(textColor = if (item.isDestructive) colors.error else colors.onSurface),
    )
}

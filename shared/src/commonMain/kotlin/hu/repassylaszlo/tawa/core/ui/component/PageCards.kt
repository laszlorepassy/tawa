package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The width of a card in a wide window. */
val CARDS_MAX_WIDTH = 520.dp

/** A page of [PageCard]s under each other, in the middle of a wide window. */
@Composable
fun CardPage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    content = content,
)

/** One thing of a page, set apart from the others by its [color]. */
@Composable
fun PageCard(
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) = Surface(Modifier.widthIn(max = CARDS_MAX_WIDTH).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = color) {
    Column(
        Modifier.padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

/**
 * A quiet card of labels with their values, each on one line; without a label the value is a sentence. [end] comes
 * under them.
 */
@Composable
fun FactsCard(
    facts: List<Pair<String?, String>>,
    title: String? = null,
    /** With it the title opens and closes what is under it, which [isOpen] says. */
    onTitleClick: (() -> Unit)? = null,
    isOpen: Boolean = true,
    end: @Composable ColumnScope.() -> Unit = {},
) = PageCard(MaterialTheme.colorScheme.surfaceContainerLow) {
    title?.let { CardTitle(it, onTitleClick, isOpen) }
    facts.forEach { (label, value) ->
        if (label == null) {
            Text(value, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
            return@forEach
        }
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                label,
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                modifier = Modifier.weight(1f).alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.End,
            )
        }
    }
    end()
}

@Composable
private fun CardTitle(title: String, onClick: (() -> Unit)?, isOpen: Boolean) {
    val toggle = onClick?.let { Modifier.clickable(role = Role.Button, onClick = it).heightIn(min = 40.dp) }
    Row(Modifier.fillMaxWidth().then(toggle ?: Modifier), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (onClick != null) {
            val arrow = if (isOpen) TawaIcons.ChevronUp else TawaIcons.ChevronDown
            Icon(arrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

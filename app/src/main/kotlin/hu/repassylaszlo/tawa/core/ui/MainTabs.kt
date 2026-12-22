package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * [content] above the tab bar. The bar covers the system navigation area, so [content] must not leave room for
 * it a second time.
 */
@Composable
fun MainTabs(selected: MainTab, onSelect: (MainTab) -> Unit, content: @Composable () -> Unit) {
    Column {
        Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)) { content() }
        NavigationBar {
            MainTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { TabLabel(stringResource(tab.label)) },
                )
            }
        }
    }
}

/**
 * Always one line: a label too long for its share of a narrow screen, or for large text, shrinks instead of
 * wrapping its last letter.
 */
@Composable
private fun TabLabel(text: String) {
    val style = LocalTextStyle.current
    Text(
        text,
        modifier = Modifier.padding(horizontal = 4.dp),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(MIN_LABEL_SIZE, style.fontSize, LABEL_SIZE_STEP),
    )
}

private val MIN_LABEL_SIZE = 5.sp
private val LABEL_SIZE_STEP = 0.25.sp

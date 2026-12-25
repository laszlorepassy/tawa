package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The page before a sitting: its opening text in large letters, to be read or recited for as long as it takes. The time
 * starts only with [onBegin]; [onCancel] leaves without a sitting. The buttons stay in sight below a long text.
 */
@Composable
fun SittingOpening(
    wording: SittingWording?,
    onBegin: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    name: String? = null,
) {
    KeepScreenOn()
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SittingName(name)
                wording?.let { SittingWordsText(it, style = MaterialTheme.typography.headlineSmall) }
            }
        }
        Column(
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryPillButton(stringResource(Str.timer_begin), onClick = onBegin)
            TextButton(onClick = onCancel) { Text(stringResource(Str.action_cancel)) }
        }
    }
}

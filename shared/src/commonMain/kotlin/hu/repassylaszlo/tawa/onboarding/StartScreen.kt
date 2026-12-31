package hu.repassylaszlo.tawa.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The first screen without a practice: a new one, and quieter, the connection with another device, and the restore
 * of a backup.
 */
@Composable
fun StartScreen(
    onCreate: () -> Unit,
    onLater: () -> Unit,
    onJoin: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = {},
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        CardPage(Modifier.padding(padding)) {
            StartText(stringResource(Str.start_title), onboardingTitleStyle(), Modifier.semantics { heading() })
            Row(
                Modifier.widthIn(max = CARDS_MAX_WIDTH),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                PrimaryPillButton(
                    "+ ${stringResource(Str.practice_list_add_practice)}",
                    onClick = onCreate,
                    modifier = Modifier.weight(1f),
                )
                LaterButton(onLater)
            }
            HorizontalDivider(Modifier.widthIn(max = CARDS_MAX_WIDTH).padding(vertical = Spacing.lg))
            StartText(
                stringResource(Str.start_join_supporting),
                MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onJoin) { Text(stringResource(Str.start_join)) }
            OutlinedButton(onClick = onRestore) { Text(stringResource(Str.start_restore)) }
        }
    }
}

/** As high as the button beside it, but grey. */
@Composable
private fun LaterButton(onClick: () -> Unit) = Button(
    onClick = onClick,
    modifier = Modifier.height(Dimens.PrimaryButtonHeight),
    colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
) { Text(stringResource(Str.start_later)) }

@Composable
private fun StartText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) = Text(text, modifier.widthIn(max = CARDS_MAX_WIDTH), color = color, textAlign = TextAlign.Center, style = style)

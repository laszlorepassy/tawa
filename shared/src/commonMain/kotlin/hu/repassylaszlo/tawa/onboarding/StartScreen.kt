package hu.repassylaszlo.tawa.onboarding

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The first screen without a practice: a new one, or those of another device. */
@Composable
fun StartScreen(onCreate: () -> Unit, onJoin: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(stringResource(Str.start_title)) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        CardPage(Modifier.padding(padding)) {
            StartText(stringResource(Str.start_create_supporting))
            PrimaryPillButton(stringResource(Str.practice_list_add_practice), onClick = onCreate)
            StartText(stringResource(Str.start_join_supporting))
            OutlinedButton(onClick = onJoin) {
                Text(stringResource(Str.start_join), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun StartText(text: String) = Text(
    text,
    Modifier.widthIn(max = CARDS_MAX_WIDTH),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

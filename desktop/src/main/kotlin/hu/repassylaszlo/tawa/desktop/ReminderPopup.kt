package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import hu.repassylaszlo.tawa.core.ui.TextSize
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.Notice
import hu.repassylaszlo.tawa.reminding.ReminderAnswerRow
import java.awt.Dialog
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

private const val WIDTH = 380
private const val CARD_HEIGHT = 124

/** The distance from the edge of the screen and from the taskbar. */
private const val MARGIN = 16

/** More than these would be higher than some screens; the rest come up as these are answered. */
private const val MOST_AT_ONCE = 4

data class ReminderActions(
    val onYes: (Notice) -> Unit,
    val onNo: (Notice) -> Unit,
    val onLater: (Notice) -> Unit,
)

/** The waiting reminders in the bottom right corner, over the other windows but without taking the keyboard. */
@Composable
fun ReminderPopup(
    notices: List<Notice>,
    textSize: Int,
    actions: ReminderActions,
    theme: @Composable (@Composable () -> Unit) -> Unit,
) {
    // Larger text needs a larger card; smaller text keeps the card, so the buttons stay easy to hit.
    val grown = maxOf(textSize, TextSize.STANDARD) / TextSize.STANDARD.toFloat()
    val shown = notices.take((MOST_AT_ONCE / grown).toInt().coerceAtLeast(1))
    CornerWindow(corner(shown.size, grown)) {
        theme { PopupContent(shown, actions, grown) }
    }
}

/** The come-back reminder, in the corner of the other pop-ups; a click on it opens the app. */
@Composable
fun ComeBackPopup(
    textSize: Int,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    theme: @Composable (@Composable () -> Unit) -> Unit,
) {
    val grown = maxOf(textSize, TextSize.STANDARD) / TextSize.STANDARD.toFloat()
    CornerWindow(corner(1, grown)) {
        theme {
            Surface(
                onClick = onOpen,
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(Str.come_back_message), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(Str.web_backup_dismiss))
                    }
                }
            }
        }
    }
}

/** A window without a frame, over the others, which does not take the keyboard. */
@Composable
private fun CornerWindow(place: Rectangle, content: @Composable () -> Unit) {
    DialogWindow(
        create = {
            ComposeDialog(owner = null, modalityType = Dialog.ModalityType.MODELESS).apply {
                title = "Tawa"
                isUndecorated = true
                isResizable = false
                isAlwaysOnTop = true
                focusableWindowState = false
                bounds = place
            }
        },
        dispose = ComposeDialog::dispose,
        update = { it.bounds = place },
    ) {
        content()
    }
}

private fun corner(cards: Int, grown: Float): Rectangle {
    // Without the taskbar.
    val free = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    val width = (WIDTH * grown).toInt()
    val height = cards * (CARD_HEIGHT * grown).toInt()
    return Rectangle(
        free.x + free.width - width - MARGIN,
        free.y + free.height - height - MARGIN,
        width,
        height,
    )
}

@Composable
fun PopupContent(notices: List<Notice>, actions: ReminderActions, grown: Float = 1f) {
    Surface(
        Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            notices.forEachIndexed { index, notice ->
                if (index > 0) HorizontalDivider()
                NoticeCard(notice, actions, grown)
            }
        }
    }
}

@Composable
private fun NoticeCard(notice: Notice, actions: ReminderActions, grown: Float) {
    Column(
        // The dividers take their pixel from the padding.
        Modifier
            .fillMaxWidth()
            .height(((CARD_HEIGHT * grown).toInt() - 1).dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            notice.practiceName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ReminderAnswerRow(
            notice,
            onYes = { actions.onYes(notice) },
            onNo = { actions.onNo(notice) },
            onLater = { actions.onLater(notice) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

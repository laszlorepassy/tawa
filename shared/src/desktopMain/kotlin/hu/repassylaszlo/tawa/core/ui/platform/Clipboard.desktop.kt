package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

@Composable
actual fun rememberTextSharing(title: String): (String) -> Unit =
    { text -> copy(text) }

@Composable
actual fun rememberTextCopying(message: String): (String) -> Unit {
    val say = rememberMessageBar()
    return { text ->
        copy(text)
        say(message)
    }
}

private fun copy(text: String) =
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)

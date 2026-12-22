package hu.repassylaszlo.tawa.core.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage

/** [captureToImage] with a second try. */
internal fun SemanticsNodeInteraction.captureSlowFrame(): ImageBitmap = try {
    captureToImage()
} catch (_: ComposeTimeoutException) {
    captureToImage()
}

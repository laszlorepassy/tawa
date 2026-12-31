package hu.repassylaszlo.tawa.reminding

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hu.repassylaszlo.tawa.core.ui.TextSizeRow
import hu.repassylaszlo.tawa.core.ui.appLanguage
import hu.repassylaszlo.tawa.core.ui.appTextSize
import hu.repassylaszlo.tawa.update.UpdatePermissionRow

/** The [GeneralSectionContent] of the phone, and the permission to install new versions, if it is missing. */
@Composable
fun GeneralSection() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    Column {
        GeneralSectionContent(
            language = context.appLanguage,
            onSelectLanguage = {
                context.appLanguage = it
                // The Activity takes its language when it is created.
                activity?.recreate()
            },
        )
        TextSizeRow(context.appTextSize) {
            context.appTextSize = it
            activity?.recreate()
        }
        UpdatePermissionRow()
        ComeBackRow()
    }
}

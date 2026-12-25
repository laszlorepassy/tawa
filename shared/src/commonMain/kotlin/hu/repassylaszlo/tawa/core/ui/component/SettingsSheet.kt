package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** A few settings over the screen they belong to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
            SectionHeader(title)
            content()
        }
    }
}

package hu.repassylaszlo.tawa.sync

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.rememberMessageBar
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/**
 * Scans the code another device shows. The camera is used by Google Play services, not by this app, so it needs no
 * permission.
 */
@Composable
fun ScanRow(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val showMessage = rememberMessageBar()
    val scanFailed = stringResource(Str.sync_scan_failed)
    SettingsNavigationRow(
        title = stringResource(Str.sync_scan),
        subtitle = stringResource(Str.sync_scan_supporting),
        onClick = {
            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
            GmsBarcodeScanning.getClient(context, options).startScan()
                .addOnSuccessListener { onCode(it.rawValue.orEmpty()) }
                .addOnFailureListener { showMessage(scanFailed) }
        },
    )
    SettingsRowDivider()
}

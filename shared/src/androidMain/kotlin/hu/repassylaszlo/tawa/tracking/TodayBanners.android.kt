package hu.repassylaszlo.tawa.tracking

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import hu.repassylaszlo.tawa.core.ui.component.Banner
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** Read again whenever the screen comes back, as from the system's settings. */
@Composable
actual fun ExactAlarmNotice() {
    val alarms = LocalContext.current.getSystemService(AlarmManager::class.java)
    var allowed by remember { mutableStateOf(alarms.canScheduleExactAlarms()) }
    LifecycleResumeEffect(alarms) {
        allowed = alarms.canScheduleExactAlarms()
        onPauseOrDispose {}
    }
    if (!allowed) ExactAlarmBanner()
}

@Composable
actual fun ExactAlarmBanner() {
    val context = LocalContext.current
    Banner(
        stringResource(Str.today_exact_alarm_banner),
        stringResource(Str.today_exact_alarm_banner_action),
    ) {
        val uri = Uri.parse("package:${context.packageName}")
        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
    }
}

package hu.repassylaszlo.tawa.onboarding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

@Composable
actual fun OnboardingExactAlarmAction(canSchedule: Boolean) {
    val context = LocalContext.current
    if (canSchedule) {
        Text(
            stringResource(Str.onboarding_exact_alarm_granted_body),
            style = onboardingBodyStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column {
            Text(
                stringResource(Str.onboarding_exact_alarm_denied_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(Str.onboarding_exact_alarm_denied_action),
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            )
        }
    }
}

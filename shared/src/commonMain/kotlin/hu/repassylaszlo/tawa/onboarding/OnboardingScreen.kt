package hu.repassylaszlo.tawa.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision

@Composable
fun onboardingTitleStyle(): TextStyle = MaterialTheme.typography.headlineMedium.copy(
    lineBreak = LineBreak.Heading,
)

@Composable
fun onboardingBodyStyle(): TextStyle = MaterialTheme.typography.bodyLarge

/** The frame of the onboarding page: a `Scaffold`, which applies the window insets. */
@Composable
fun OnboardingScaffold(onFinish: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.lg)) {
                PrimaryPillButton(text = stringResource(Str.onboarding_action_finish), onClick = onFinish)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = Spacing.xl)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight),
                    verticalArrangement = Arrangement.Center,
                ) {
                    content()
                }
            }
        }
    }
}

/** There only while a permission can be asked for. */
@Composable
fun OnboardingPermissionsPage(
    permission: NotificationPermissionDecision,
    canScheduleExactAlarms: Boolean,
    onPermissionRequested: () -> Unit,
) {
    Column {
        Text(
            stringResource(Str.onboarding_screen2_title),
            style = onboardingTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        OnboardingPermissionAction(decision = permission, onRequested = onPermissionRequested)
        Spacer(modifier = Modifier.height(Spacing.xl))
        OnboardingExactAlarmAction(canSchedule = canScheduleExactAlarms)
    }
}

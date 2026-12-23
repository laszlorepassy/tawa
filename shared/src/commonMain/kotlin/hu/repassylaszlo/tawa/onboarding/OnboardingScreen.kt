package hu.repassylaszlo.tawa.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetPicker
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision

/** Gap between pager segments, and between the page body and its permission rows. */
private val PagerSegmentGap = 6.dp

@Composable
fun onboardingTitleStyle(): TextStyle = MaterialTheme.typography.headlineMedium.copy(
    lineBreak = LineBreak.Heading,
)

@Composable
fun onboardingBodyStyle(): TextStyle = MaterialTheme.typography.bodyLarge

/** The frame of every onboarding page: a `Scaffold`, which applies the window insets. */
@Composable
fun OnboardingScaffold(
    state: OnboardingUiState,
    onPrimaryAction: () -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        bottomBar = {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.lg)) {
                val labelRes = when {
                    state.page == OnboardingPage.Intro && state.presets.isEmpty() -> Str.onboarding_action_skip
                    state.isLastPage -> Str.onboarding_action_finish
                    else -> Str.onboarding_action_continue
                }
                PrimaryPillButton(text = stringResource(labelRes), onClick = onPrimaryAction)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = Spacing.xl)) {
            Box(modifier = Modifier.height(Spacing.xxl + Spacing.lg).padding(top = Spacing.xl)) {
                if (state.showsProgress) {
                    ProgressSegments(pageCount = state.pages.size, currentIndex = state.index)
                }
            }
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

/** The current one in the text colour and the others in the control stroke. */
@Composable
private fun ProgressSegments(pageCount: Int, currentIndex: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(PagerSegmentGap)) {
        repeat(pageCount) { index ->
            val color = if (index == currentIndex) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.outline
            }
            Box(
                modifier = Modifier
                    .size(width = Dimens.PagerSegmentWidth, height = Dimens.PagerSegmentHeight)
                    .background(color = color, shape = CircleShape),
            )
        }
    }
}

/** The first page offers the presets; ticking none skips them. */
@Composable
fun OnboardingIntroPage(presets: Set<PracticePreset>, onTogglePreset: (PracticePreset) -> Unit) {
    Column {
        Text(
            stringResource(Str.onboarding_screen1_title),
            style = onboardingTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
        )
        PresetPicker(
            selected = presets,
            onToggle = onTogglePreset,
            modifier = Modifier.padding(top = Spacing.lg),
        )
    }
}

/** The second page, there only while a permission can be asked for. */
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

package hu.repassylaszlo.tawa.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Reads the permissions again on `ON_RESUME`, since they may have been changed in the system's settings. */
@Composable
fun OnboardingRoute(
    onFinished: (usesPresets: Boolean) -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    OnboardingScaffold(
        state = state,
        onPrimaryAction = {
            if (state.isLastPage) {
                onFinished(state.presets.isNotEmpty())
                viewModel.finish()
            } else {
                viewModel.next()
            }
        },
    ) {
        when (state.page) {
            OnboardingPage.Intro -> OnboardingIntroPage(
                presets = state.presets,
                onTogglePreset = viewModel::togglePreset,
            )
            OnboardingPage.Permissions -> OnboardingPermissionsPage(
                permission = state.permission,
                canScheduleExactAlarms = state.canScheduleExactAlarms,
                onPermissionRequested = viewModel::recordRequestedNotificationPermission,
            )
        }
    }
}

package app.tostrr.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.tostrr.ui.architecture.OnSideEffect
import app.tostrr.ui.architecture.watchAsState
import app.tostrr.ui.common.openLiveUpdateSettings
import app.tostrr.ui.onboarding.OnboardingViewModel.Action
import app.tostrr.ui.onboarding.OnboardingViewModel.SideEffect
import app.tostrr.ui.onboarding.components.OnboardingContent
import org.koin.androidx.compose.koinViewModel

/** Shown once after the login: allow the notifications, then the Live Updates. It ends by marking itself done. */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = koinViewModel()) {
    val state by viewModel.watchAsState()
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.handle(Action.OnNotificationsAnswered(granted))
    }

    // First shown, or back from the system settings: the permission and the Live Updates may have changed.
    LifecycleResumeEffect(viewModel) {
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val granted = !canAsk ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        viewModel.handle(Action.OnShown(notificationsGranted = granted, canAskNotifications = canAsk))
        onPauseOrDispose {}
    }

    OnSideEffect(viewModel) { effect ->
        when (effect) {
            SideEffect.RequestNotificationPermission -> askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            SideEffect.OpenLiveUpdateSettings -> openLiveUpdateSettings(context)
        }
    }

    OnboardingContent(
        state = state,
        onPrimary = { step ->
            viewModel.handle(
                when (step) {
                    OnboardingViewModel.Step.NOTIFICATIONS -> Action.OnEnableNotifications
                    OnboardingViewModel.Step.LIVE_UPDATES -> Action.OnAllowLiveUpdates
                },
            )
        },
        onLater = { viewModel.handle(Action.OnLater) },
    )
}

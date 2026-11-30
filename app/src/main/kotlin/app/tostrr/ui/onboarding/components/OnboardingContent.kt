package app.tostrr.ui.onboarding.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tostrr.R
import app.tostrr.ui.onboarding.OnboardingViewModel.State
import app.tostrr.ui.onboarding.OnboardingViewModel.Step
import app.tostrr.ui.theme.TostrrColors

/** One step at a time: an example of what it brings, its words, and the button that asks for it in a sticky footer. */
@Composable
internal fun OnboardingContent(state: State, onPrimary: (Step) -> Unit, onLater: () -> Unit) {
    val step = state.step
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (step != null) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = { onPrimary(step) },
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        Text(
                            stringResource(
                                when (step) {
                                    Step.NOTIFICATIONS -> R.string.onboarding_notifications_button
                                    Step.LIVE_UPDATES -> R.string.onboarding_live_button
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    TextButton(onClick = onLater, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.onboarding_later), color = TostrrColors.Muted)
                    }
                }
            }
        },
    ) { padding ->
        if (step == null) return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.steps.size > 1) OnboardingDots(count = state.steps.size, current = state.index)
            Spacer(Modifier.height(24.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                },
                label = "onboarding step",
            ) { shown ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (shown) {
                        Step.NOTIFICATIONS -> NotificationsIllustration()
                        Step.LIVE_UPDATES -> LiveUpdateIllustration()
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(
                            when (shown) {
                                Step.NOTIFICATIONS -> R.string.onboarding_notifications_title
                                Step.LIVE_UPDATES -> R.string.onboarding_live_title
                            },
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(
                            when (shown) {
                                Step.NOTIFICATIONS -> R.string.onboarding_notifications_text
                                Step.LIVE_UPDATES -> R.string.onboarding_live_text
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TostrrColors.Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

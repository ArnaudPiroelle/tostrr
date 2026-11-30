package app.tostrr.ui.onboarding

import app.tostrr.testing.MainDispatcherRule
import app.tostrr.testing.TestGraph
import app.tostrr.testing.sideEffects
import app.tostrr.testing.watch
import app.tostrr.ui.onboarding.OnboardingViewModel.Action
import app.tostrr.ui.onboarding.OnboardingViewModel.SideEffect
import app.tostrr.ui.onboarding.OnboardingViewModel.Step
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OnboardingViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val graph = TestGraph().apply {
        liveUpdates.promotionAllowed.value = false
        liveUpdates.systemAllows = false
    }

    private fun shown(granted: Boolean = false) = Action.OnShown(notificationsGranted = granted, canAskNotifications = true)

    @Test fun `asks for the notifications, then the Live Updates, then is done`() = runTest {
        val viewModel = graph.onboardingViewModel()
        watch(viewModel)
        val effects = sideEffects(viewModel)

        viewModel.handle(shown())
        assertEquals(listOf(Step.NOTIFICATIONS, Step.LIVE_UPDATES), viewModel.state.value.steps)
        assertEquals(Step.NOTIFICATIONS, viewModel.state.value.step)

        viewModel.handle(Action.OnEnableNotifications)
        viewModel.handle(Action.OnNotificationsAnswered(granted = true))
        assertEquals(Step.LIVE_UPDATES, viewModel.state.value.step)

        viewModel.handle(Action.OnAllowLiveUpdates)
        assertEquals(listOf(SideEffect.RequestNotificationPermission, SideEffect.OpenLiveUpdateSettings), effects)
        assertFalse(graph.onboarding.done.value)

        // Back from the system settings with the Live Updates allowed.
        graph.liveUpdates.systemAllows = true
        viewModel.handle(shown(granted = true))
        assertTrue(graph.onboarding.done.value)
    }

    @Test fun `what is already allowed is left out, and with nothing left it ends at once`() = runTest {
        val viewModel = graph.onboardingViewModel()
        watch(viewModel)
        viewModel.handle(shown(granted = true))
        assertEquals(listOf(Step.LIVE_UPDATES), viewModel.state.value.steps)

        val allowed = TestGraph().onboardingViewModel()
        watch(allowed)
        allowed.handle(shown(granted = true))
        // The other graph allows the Live Updates by default: nothing to ask, done at once.
        assertTrue(allowed.state.value.steps.isEmpty())
    }

    @Test fun `later moves on, and the last later ends it`() = runTest {
        val viewModel = graph.onboardingViewModel()
        watch(viewModel)
        viewModel.handle(shown())

        viewModel.handle(Action.OnLater)
        assertEquals(Step.LIVE_UPDATES, viewModel.state.value.step)
        viewModel.handle(Action.OnLater)

        assertTrue(graph.onboarding.done.value)
    }

    @Test fun `refused notifications end it, the Live Updates being of no use without them`() = runTest {
        val viewModel = graph.onboardingViewModel()
        watch(viewModel)
        viewModel.handle(shown())

        viewModel.handle(Action.OnNotificationsAnswered(granted = false))

        assertTrue(graph.onboarding.done.value)
    }
}

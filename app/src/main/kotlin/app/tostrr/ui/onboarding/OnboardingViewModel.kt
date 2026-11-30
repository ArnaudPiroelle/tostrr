package app.tostrr.ui.onboarding

import androidx.lifecycle.viewModelScope
import app.tostrr.domain.notification.usecase.ObserveLiveUpdatePromotionUseCase
import app.tostrr.domain.notification.usecase.RecheckLiveUpdatePromotionUseCase
import app.tostrr.domain.onboarding.usecase.CompleteOnboardingUseCase
import app.tostrr.ui.architecture.BaseAction
import app.tostrr.ui.architecture.BaseSideEffect
import app.tostrr.ui.architecture.BaseState
import app.tostrr.ui.architecture.BaseViewModel
import app.tostrr.ui.onboarding.OnboardingViewModel.Action
import app.tostrr.ui.onboarding.OnboardingViewModel.SideEffect
import app.tostrr.ui.onboarding.OnboardingViewModel.State
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.koin.android.annotation.KoinViewModel

/**
 * The onboarding shown once between the login and the orders: a step to allow the notifications, then one to let the
 * live progress be promoted to a Live Update. A step already done is left out; with none left, the onboarding ends at
 * once. Finished or skipped, it never comes back.
 */
@KoinViewModel
class OnboardingViewModel(
    private val observeLiveUpdatePromotionUseCase: ObserveLiveUpdatePromotionUseCase,
    private val recheckLiveUpdatePromotionUseCase: RecheckLiveUpdatePromotionUseCase,
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
) : BaseViewModel<Action, State, SideEffect>() {

    private val progress = MutableStateFlow(State())

    override val state: StateFlow<State> = progress.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), progress.value)

    override suspend fun onHandle(action: Action) {
        when (action) {
            is Action.OnShown -> shown(action)
            Action.OnEnableNotifications -> dispatchSideEffect(SideEffect.RequestNotificationPermission)
            is Action.OnNotificationsAnswered -> if (action.granted) next() else finish()
            Action.OnAllowLiveUpdates -> dispatchSideEffect(SideEffect.OpenLiveUpdateSettings)
            Action.OnLater -> next()
        }
    }

    /** The first time, picks the steps still to do; afterwards (back from the system settings), moves on once allowed. */
    private fun shown(action: Action.OnShown) {
        recheckLiveUpdatePromotionUseCase()
        val promotionAllowed = observeLiveUpdatePromotionUseCase().value
        val current = progress.value
        if (current.steps.isEmpty()) {
            val steps = listOfNotNull(
                Step.NOTIFICATIONS.takeIf { action.canAskNotifications && !action.notificationsGranted },
                Step.LIVE_UPDATES.takeIf { !promotionAllowed },
            )
            if (steps.isEmpty()) finish() else progress.value = State(steps, 0)
        } else if (current.step == Step.LIVE_UPDATES && promotionAllowed) {
            next()
        }
    }

    private fun next() {
        val current = progress.value
        if (current.index + 1 < current.steps.size) progress.value = current.copy(index = current.index + 1) else finish()
    }

    private fun finish() = completeOnboardingUseCase()

    enum class Step { NOTIFICATIONS, LIVE_UPDATES }

    data class State(
        /** The steps to go through, empty until the screen is first shown. */
        val steps: List<Step> = emptyList(),
        val index: Int = 0,
    ) : BaseState {
        val step: Step? get() = steps.getOrNull(index)
    }

    sealed class Action : BaseAction {
        /** The screen is shown, first or back from the system settings, with the notifications' permission as it is. */
        data class OnShown(val notificationsGranted: Boolean, val canAskNotifications: Boolean) : Action()
        data object OnEnableNotifications : Action()
        data class OnNotificationsAnswered(val granted: Boolean) : Action()
        data object OnAllowLiveUpdates : Action()

        /** The step is skipped for now; the settings keep a way back to it. */
        data object OnLater : Action()
    }

    sealed class SideEffect : BaseSideEffect {
        /** Android's runtime permission dialog for the notifications (Android 13+). */
        data object RequestNotificationPermission : SideEffect()

        /** The system setting that lets the live progress be promoted. */
        data object OpenLiveUpdateSettings : SideEffect()
    }
}

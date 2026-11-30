package app.tostrr.domain.onboarding

import kotlinx.coroutines.flow.StateFlow

/** Whether the onboarding (notifications, then Live Updates) has been gone through: it is shown only once. */
interface OnboardingRepository {
    val done: StateFlow<Boolean>

    fun markDone()
}

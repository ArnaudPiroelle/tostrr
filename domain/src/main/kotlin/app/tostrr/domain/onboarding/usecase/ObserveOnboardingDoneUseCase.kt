package app.tostrr.domain.onboarding.usecase

import app.tostrr.domain.onboarding.OnboardingRepository
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.Factory

/** Whether the onboarding was gone through, so it isn't shown again. */
@Factory
class ObserveOnboardingDoneUseCase(private val repository: OnboardingRepository) {
    operator fun invoke(): StateFlow<Boolean> = repository.done
}

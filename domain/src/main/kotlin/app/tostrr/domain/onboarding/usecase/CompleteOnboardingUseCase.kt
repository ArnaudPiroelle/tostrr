package app.tostrr.domain.onboarding.usecase

import app.tostrr.domain.onboarding.OnboardingRepository
import org.koin.core.annotation.Factory

/** The onboarding is over, finished or skipped: it won't come back. */
@Factory
class CompleteOnboardingUseCase(private val repository: OnboardingRepository) {
    operator fun invoke() = repository.markDone()
}

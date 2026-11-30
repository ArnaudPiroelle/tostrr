package app.tostrr.domain.notification.usecase

import app.tostrr.domain.notification.LiveUpdatePublisher
import org.koin.core.annotation.Factory

/** Looks again whether the progress notification may be promoted, and posts it again once it may. */
@Factory
class RecheckLiveUpdatePromotionUseCase(private val publisher: LiveUpdatePublisher) {
    operator fun invoke() = publisher.recheckPromotion()
}

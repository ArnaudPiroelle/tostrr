package app.tostrr.domain.notification.usecase

import app.tostrr.domain.notification.LiveUpdatePublisher
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.Factory

/** Whether Android lets the progress notification be promoted to a Live Update. */
@Factory
class ObserveLiveUpdatePromotionUseCase(private val publisher: LiveUpdatePublisher) {
    operator fun invoke(): StateFlow<Boolean> = publisher.promotionAllowed
}

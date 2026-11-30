package app.tostrr.domain.notification.usecase

import app.tostrr.domain.notification.LiveUpdate
import app.tostrr.domain.notification.LiveUpdatePublisher
import org.koin.core.annotation.Factory

/** Shows [LiveUpdate]s as the ongoing progress notifications, and takes away the others. */
@Factory
class PublishLiveUpdatesUseCase(private val publisher: LiveUpdatePublisher) {
    operator fun invoke(updates: List<LiveUpdate>) = publisher.publish(updates)
}

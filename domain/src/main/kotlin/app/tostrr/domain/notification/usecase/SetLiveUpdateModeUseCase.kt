package app.tostrr.domain.notification.usecase

import app.tostrr.domain.notification.LiveUpdateMode
import app.tostrr.domain.notification.NotificationSettingsRepository
import org.koin.core.annotation.Factory

/** Picks what the ongoing progress notification follows; it changes at once. */
@Factory
class SetLiveUpdateModeUseCase(private val repository: NotificationSettingsRepository) {
    operator fun invoke(mode: LiveUpdateMode) {
        val current = repository.settings.value
        if (current.liveUpdateMode != mode) repository.save(current.copy(liveUpdateMode = mode))
    }
}

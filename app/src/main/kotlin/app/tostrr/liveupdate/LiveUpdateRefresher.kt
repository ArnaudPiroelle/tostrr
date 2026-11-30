package app.tostrr.liveupdate

import app.tostrr.di.AppModule
import app.tostrr.domain.notification.usecase.ObserveLiveUpdatesUseCase
import app.tostrr.domain.notification.usecase.PublishLiveUpdatesUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

/**
 * Keeps the ongoing progress notifications in step with the orders, the ship tracking and the settings: each sync,
 * snapshot or settings change posts them again (worked out off the main thread: the ship's progress walks its lane).
 */
@Single
class LiveUpdateRefresher(
    private val scope: CoroutineScope,
    @Named(AppModule.BACKGROUND) private val background: CoroutineDispatcher,
    private val observeLiveUpdatesUseCase: ObserveLiveUpdatesUseCase,
    private val publishLiveUpdatesUseCase: PublishLiveUpdatesUseCase,
) {

    /** Starts for the life of the process; called once at startup. */
    fun start() {
        scope.launch {
            observeLiveUpdatesUseCase().flowOn(background).collect { publishLiveUpdatesUseCase(it) }
        }
    }
}

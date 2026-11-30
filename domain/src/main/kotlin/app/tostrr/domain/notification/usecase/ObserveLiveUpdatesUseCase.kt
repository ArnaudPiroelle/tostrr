package app.tostrr.domain.notification.usecase

import app.tostrr.domain.notification.LiveUpdate
import app.tostrr.domain.notification.LiveUpdates
import app.tostrr.domain.notification.NotificationSettingsRepository
import app.tostrr.domain.order.OrderRepository
import app.tostrr.domain.shipping.ShipTrackingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.core.annotation.Factory

/** The ongoing progress notifications to show, again on each sync, ship snapshot or settings change. */
@Factory
class ObserveLiveUpdatesUseCase(
    private val orders: OrderRepository,
    private val ships: ShipTrackingRepository,
    private val settings: NotificationSettingsRepository,
) {
    operator fun invoke(): Flow<List<LiveUpdate>> =
        combine(orders.orders, ships.snapshot, settings.settings) { orders, snapshot, settings ->
            LiveUpdates.of(orders, snapshot, settings)
        }.distinctUntilChanged()
}

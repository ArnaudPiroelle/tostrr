package app.tostrr.domain.checklist.usecase

import app.tostrr.domain.order.OrderRepository
import app.tostrr.domain.order.VehicleModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Factory

/** The model of the order, which picks the questions of a checklist not started yet. */
@Factory
class ObserveChecklistModelUseCase(private val orders: OrderRepository) {
    operator fun invoke(ref: String): Flow<VehicleModel> =
        orders.orders.map { list -> list.firstOrNull { it.reference == ref }?.model ?: VehicleModel.UNKNOWN }.distinctUntilChanged()
}

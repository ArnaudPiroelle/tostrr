package app.tostrr.domain.checklist.usecase

import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.domain.checklist.ChecklistRepository
import app.tostrr.domain.checklist.ChecklistScope
import app.tostrr.domain.order.OrderRepository
import app.tostrr.domain.order.VehicleModel
import org.koin.core.annotation.Factory

/**
 * Creates the checklist at [level] on its first screen, with the questions of the order's model; a checklist already
 * started is left as it is.
 */
@Factory
class StartChecklistUseCase(private val repository: ChecklistRepository, private val orders: OrderRepository) {
    suspend operator fun invoke(ref: String, level: ChecklistLevel) {
        val model = orders.orders.value.firstOrNull { it.reference == ref }?.model ?: VehicleModel.UNKNOWN
        repository.start(ref, ChecklistScope(model, level))
    }
}

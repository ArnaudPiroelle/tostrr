package app.tostrr.domain.notification

import app.tostrr.domain.order.DeliveryCountdown
import app.tostrr.domain.order.Order
import app.tostrr.domain.order.StepKind
import app.tostrr.domain.order.deliveryCountdown
import app.tostrr.domain.shipping.ShipSnapshot
import app.tostrr.domain.shipping.ShipVoyages
import app.tostrr.domain.shipping.VoyageProgress
import java.time.LocalDate
import java.time.ZoneId

/** What an order's ongoing progress notification shows; the notifier words it. One per order awaiting delivery. */
sealed interface LiveUpdate {
    val reference: String
    val modelName: String

    /** The order's [steps] in their order, the first [reached] of them done, [next] the one ahead (null once all are). */
    data class Steps(
        override val reference: String,
        override val modelName: String,
        val steps: List<StepKind>,
        val reached: Int,
        val next: StepKind?,
    ) : LiveUpdate

    /**
     * The [ship] that may carry the car (the site's first candidate, [otherShips] more being possible), heading for
     * [nextPort] or lying there when [atBerth]. Its route has [legs] legs between its ports of call, [legsSailed] of
     * them sailed (with a share of the one it is on; null when unknown); [progress] is the share of the route's length
     * sailed (0 to 1, null when unknown).
     */
    data class Transport(
        override val reference: String,
        override val modelName: String,
        val ship: String,
        val nextPort: String?,
        val eta: LocalDate?,
        val atBerth: Boolean,
        val legs: Int,
        val legsSailed: Double?,
        val progress: Double?,
        val otherShips: Int,
    ) : LiveUpdate

    /** [daysLeft] days before the appointment (0 on the day), at [appointmentAtEpochMs] when its hour is known. */
    data class Delivery(
        override val reference: String,
        override val modelName: String,
        val daysLeft: Int,
        val appointmentAtEpochMs: Long?,
        val appointment: String?,
        val deliveryCenter: String?,
    ) : LiveUpdate
}

object LiveUpdates {
    /** How many days before the appointment the delivery week starts. */
    const val DELIVERY_WEEK_DAYS = 7

    /** One update per order awaiting delivery that [settings] has something to show for; none while they are turned off. */
    fun of(
        orders: List<Order>,
        snapshot: ShipSnapshot?,
        settings: NotificationSettings,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<LiveUpdate> =
        if (!settings.isEnabled(NotificationKind.LIVE_UPDATE)) emptyList()
        else orders.mapNotNull { of(it, snapshot, settings.liveUpdateMode, now, zone) }

    fun of(order: Order, snapshot: ShipSnapshot?, mode: LiveUpdateMode, now: Long, zone: ZoneId): LiveUpdate? {
        if (!order.awaitingDelivery) return null
        return when (mode) {
            LiveUpdateMode.ORDER -> steps(order)
            LiveUpdateMode.TRANSPORT -> transport(order, snapshot)
            LiveUpdateMode.DELIVERY_WEEK -> deliveryWeek(order, now, zone)
            LiveUpdateMode.AUTO -> deliveryWeek(order, now, zone)
                ?: transport(order, snapshot).takeUnless { ShipVoyages.arrived(order, snapshot) }
                ?: steps(order)
        }
    }

    private fun steps(order: Order): LiveUpdate.Steps {
        val reached = order.steps.indexOfFirst { !it.done }.let { if (it == -1) order.steps.size else it }
        return LiveUpdate.Steps(order.reference, order.modelName, order.steps.map { it.kind }, reached, order.steps.getOrNull(reached)?.kind)
    }

    private fun transport(order: Order, snapshot: ShipSnapshot?): LiveUpdate.Transport? {
        val voyage = ShipVoyages.of(order, snapshot) ?: return null
        val ship = voyage.candidates.first().ship
        return LiveUpdate.Transport(
            reference = order.reference,
            modelName = order.modelName,
            ship = ship.name,
            nextPort = ship.nextPort,
            eta = ship.eta,
            atBerth = ship.atBerth,
            legs = VoyageProgress.legs(ship),
            legsSailed = VoyageProgress.legsSailed(ship),
            progress = VoyageProgress.of(ship),
            otherShips = voyage.candidates.size - 1,
        )
    }

    /** The countdown to the delivery, only in the last [DELIVERY_WEEK_DAYS] days before a confirmed appointment. */
    private fun deliveryWeek(order: Order, now: Long, zone: ZoneId): LiveUpdate.Delivery? {
        if (!order.hasAppointment) return null
        val days = (order.deliveryCountdown(now, zone) as? DeliveryCountdown.Appointment)?.days ?: return null
        if (days !in 0..DELIVERY_WEEK_DAYS) return null
        return LiveUpdate.Delivery(order.reference, order.modelName, days.toInt(), order.appointmentAtEpochMs, order.appointment, order.deliveryCenter)
    }
}

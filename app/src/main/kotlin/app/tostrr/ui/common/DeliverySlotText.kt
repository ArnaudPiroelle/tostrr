package app.tostrr.ui.common

import android.content.res.Resources
import app.tostrr.R
import app.tostrr.domain.order.Order
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The slot under an order on the cards and widgets: a dated appointment with its month abbreviated, so it fits
 * beside the car with its time (`15 déc. à 11h30`), else what Tesla gives ([Order.deliverySlot]).
 */
internal fun deliverySlotText(order: Order, resources: Resources): String? {
    val at = order.appointmentAtEpochMs?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) } ?: return order.deliverySlot
    val locale = Locale.getDefault()
    fun pattern(id: Int) = DateTimeFormatter.ofPattern(resources.getString(id), locale)
    return resources.getString(
        R.string.order_slot_appointment,
        at.format(pattern(R.string.order_slot_day_pattern)),
        at.format(pattern(R.string.order_slot_time_pattern)),
    )
}

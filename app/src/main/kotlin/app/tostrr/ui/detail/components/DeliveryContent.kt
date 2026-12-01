package app.tostrr.ui.detail.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.tostrr.R
import app.tostrr.domain.deliverycenter.DeliveryCenter
import app.tostrr.domain.deliverycenter.placeQuery
import app.tostrr.domain.order.DeliveryMethod
import app.tostrr.domain.order.Order
import app.tostrr.domain.order.appointmentEvent

@Composable
internal fun DeliveryContent(order: Order, center: DeliveryCenter?) {
    val centerName = order.deliveryCenter?.takeIf { it.isNotBlank() }
    centerName?.let { DeliveryCenterRow(it, center) }
    KeyValue(
        stringResource(R.string.detail_delivery_method),
        order.deliveryMethod?.let {
            stringResource(if (it == DeliveryMethod.HOME) R.string.detail_delivery_method_home else R.string.detail_delivery_method_pickup)
        },
    )
    KeyValue(stringResource(R.string.detail_delivery_appointment), order.appointment)
    order.appointmentEvent()?.let { event ->
        AddToCalendarRow(
            event,
            title = stringResource(R.string.detail_delivery_calendar_title, order.modelName),
            // At home, the centre's address would be the wrong place.
            location = centerName?.takeIf { order.deliveryMethod != DeliveryMethod.HOME }?.let { placeQuery(it, center) },
            description = listOfNotNull(order.appointment, stringResource(R.string.detail_delivery_calendar_order, order.reference)).joinToString("\n"),
        )
    }
    // A chosen appointment makes the window moot.
    KeyValue(stringResource(R.string.detail_delivery_window), order.deliveryWindow.takeUnless { order.hasAppointment })
    KeyValue(stringResource(R.string.detail_delivery_eta), order.etaToDeliveryCenter)
    if (order.deliveryMethod == null && listOf(order.deliveryCenter, order.appointment, order.deliveryWindow, order.etaToDeliveryCenter).all { it.isNullOrBlank() }) {
        Empty(stringResource(R.string.detail_delivery_empty))
    }
}

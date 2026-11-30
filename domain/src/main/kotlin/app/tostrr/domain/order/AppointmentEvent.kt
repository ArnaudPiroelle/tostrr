package app.tostrr.domain.order

import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** When the delivery appointment goes in a calendar. */
sealed interface AppointmentEvent {
    /** Tesla gave the hour: from [startEpochMs] to [endEpochMs]. */
    data class Timed(val startEpochMs: Long, val endEpochMs: Long) : AppointmentEvent

    /** Only the [day] could be read from Tesla's text: the event lasts the day, the text tells the hour. */
    data class AllDay(val day: LocalDate) : AppointmentEvent
}

/**
 * The confirmed appointment as a calendar event, [APPOINTMENT_DURATION_MS] long, or null when there is none or not even
 * its day can be read.
 */
fun Order.appointmentEvent(zone: ZoneId = ZoneId.systemDefault()): AppointmentEvent? {
    if (!hasAppointment) return null
    appointmentAtEpochMs?.let { return AppointmentEvent.Timed(it, it + APPOINTMENT_DURATION_MS) }
    return appointmentDay(zone)?.let(AppointmentEvent::AllDay)
}

/** Tesla gives no length; an hour is what a handover usually takes. */
val APPOINTMENT_DURATION_MS = TimeUnit.HOURS.toMillis(1)

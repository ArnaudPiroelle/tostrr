package app.tostrr.ui.detail.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.tostrr.R
import app.tostrr.domain.order.AppointmentEvent
import java.time.ZoneId

/**
 * Opens the calendar app on a new event for the delivery appointment, filled in; the user saves it there. No calendar
 * permission is needed, and nothing is written without the user.
 */
@Composable
internal fun AddToCalendarRow(event: AppointmentEvent, title: String, location: String?, description: String) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.weight(0.45f))
        ActionLink(
            Icons.Filled.EventAvailable,
            stringResource(R.string.detail_delivery_add_to_calendar),
            onClick = {
                try {
                    context.startActivity(calendarIntent(event, title, location, description))
                } catch (_: ActivityNotFoundException) {
                    // No calendar app: nothing to open.
                }
            },
            modifier = Modifier.weight(0.55f),
        )
    }
}

private fun calendarIntent(event: AppointmentEvent, title: String, location: String?, description: String): Intent =
    Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, title)
        .putExtra(CalendarContract.Events.DESCRIPTION, description)
        .apply { location?.let { putExtra(CalendarContract.Events.EVENT_LOCATION, it) } }
        .apply {
            when (event) {
                is AppointmentEvent.Timed -> {
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startEpochMs)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endEpochMs)
                }
                is AppointmentEvent.AllDay -> {
                    val start = event.day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
                }
            }
        }

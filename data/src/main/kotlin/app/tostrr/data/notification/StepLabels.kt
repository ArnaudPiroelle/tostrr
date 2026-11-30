package app.tostrr.data.notification

import androidx.annotation.StringRes
import app.tostrr.data.R
import app.tostrr.domain.order.StepKind

/** A step's name, as the notifications write it. */
@get:StringRes
internal val StepKind.labelRes: Int
    get() = when (this) {
        StepKind.ORDERED -> R.string.step_ordered
        StepKind.VIN_ASSIGNED -> R.string.step_vin_assigned
        StepKind.BUILT -> R.string.step_built
        StepKind.DOCUMENTS_SENT -> R.string.step_documents_sent
        StepKind.REGISTERED -> R.string.step_registered
        StepKind.DELIVERY -> R.string.step_delivery
    }

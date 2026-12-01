package app.tostrr.ui.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Anchor
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tostrr.R
import app.tostrr.domain.shipping.ShipVoyage
import app.tostrr.domain.shipping.portDisplayName
import app.tostrr.domain.shipping.shipDisplayName
import app.tostrr.ui.theme.TostrrColors

/** Stands in for the globe once every ship that may carry the car lies at the end of its route. */
@Composable
internal fun ShipArrivedBanner(voyage: ShipVoyage) {
    val first = voyage.candidates.first().ship
    Surface(shape = RoundedCornerShape(12.dp), color = TostrrColors.SurfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Anchor, contentDescription = null, tint = TostrrColors.Accent, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    pluralStringResource(R.plurals.detail_shipping_arrived_title, voyage.candidates.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    if (voyage.uncertain) {
                        stringResource(R.string.detail_shipping_arrived_candidates, voyage.candidates.size)
                    } else {
                        stringResource(
                            R.string.detail_shipping_arrived_body,
                            shipDisplayName(first.name),
                            first.nextPort?.let(::portDisplayName).orEmpty(),
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TostrrColors.Muted,
                )
            }
        }
    }
}

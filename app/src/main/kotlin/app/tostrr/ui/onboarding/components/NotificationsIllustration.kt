package app.tostrr.ui.onboarding.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Pin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tostrr.R

/** Three notifications Tostrr sends, stacked as in the shade, the older ones fading behind. */
@Composable
internal fun NotificationsIllustration() {
    IllustrationBackdrop {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MockNotification(
                Icons.Filled.EventAvailable,
                stringResource(R.string.onboarding_mock_appointment_title),
                stringResource(R.string.onboarding_mock_appointment_text),
            )
            MockNotification(
                Icons.Filled.DirectionsBoat,
                stringResource(R.string.onboarding_mock_ship_title),
                stringResource(R.string.onboarding_mock_ship_text),
                Modifier.padding(horizontal = 8.dp).scale(0.96f).alpha(0.85f),
            )
            MockNotification(
                Icons.Filled.Pin,
                stringResource(R.string.onboarding_mock_vin_title),
                stringResource(R.string.onboarding_mock_vin_text),
                Modifier.padding(horizontal = 16.dp).scale(0.92f).alpha(0.6f),
            )
        }
    }
}

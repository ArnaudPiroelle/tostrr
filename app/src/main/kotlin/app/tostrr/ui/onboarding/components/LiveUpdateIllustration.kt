package app.tostrr.ui.onboarding.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tostrr.R

/** The live progress as the phone shows it: the chip by the camera, then its notification with the steps' bar. */
@Composable
internal fun LiveUpdateIllustration() {
    IllustrationBackdrop {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
            MockStatusBarPill(Icons.Filled.DirectionsCar, stringResource(R.string.onboarding_mock_live_chip))
            MockNotification(
                Icons.Filled.DirectionsCar,
                stringResource(R.string.onboarding_mock_live_title),
                stringResource(R.string.onboarding_mock_live_text),
            ) {
                MockStepsBar(steps = 5, reached = 2, icon = Icons.Filled.DirectionsCar, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

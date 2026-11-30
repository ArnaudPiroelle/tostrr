package app.tostrr.ui.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tostrr.R
import app.tostrr.ui.theme.TostrrColors

/**
 * Says that Android keeps the live progress out of the status bar and the lock screen (Live Updates turned off for the
 * app, as some phones do by default), with a button to the system setting.
 */
@Composable
internal fun LiveUpdateBlockedRow(onAllow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = TostrrColors.Accent, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.settings_live_update_blocked),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = TostrrColors.Muted,
        )
        TextButton(onClick = onAllow) { Text(stringResource(R.string.settings_live_update_allow)) }
    }
}

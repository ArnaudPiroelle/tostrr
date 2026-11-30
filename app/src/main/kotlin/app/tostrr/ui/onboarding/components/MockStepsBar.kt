package app.tostrr.ui.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.tostrr.ui.theme.TostrrColors

/**
 * The live progress' bar as Android draws it: [steps] segments with a point between two, filled up to the point
 * [reached], where [icon] stands.
 */
@Composable
internal fun MockStepsBar(steps: Int, reached: Int, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(steps) { index ->
            val filled = index < reached
            Box(
                Modifier
                    .weight(1f)
                    .height(if (filled) 6.dp else 4.dp)
                    .background(if (filled) TostrrColors.Accent else TostrrColors.Track, CircleShape),
            )
            if (index < steps - 1) {
                if (index + 1 == reached) {
                    Icon(icon, contentDescription = null, tint = TostrrColors.Accent, modifier = Modifier.size(20.dp))
                } else {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(if (index + 1 < reached) TostrrColors.Accent else TostrrColors.Track, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}

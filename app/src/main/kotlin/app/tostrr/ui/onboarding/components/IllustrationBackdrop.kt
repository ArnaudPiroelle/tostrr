package app.tostrr.ui.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import app.tostrr.ui.theme.TostrrColors

/** The stage of a step's example: a rounded panel lit by a glow of the accent colour from above. */
@Composable
internal fun IllustrationBackdrop(content: @Composable BoxScope.() -> Unit) {
    val glow = Brush.radialGradient(listOf(TostrrColors.Accent.copy(alpha = 0.28f), TostrrColors.Surface))
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 320.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(TostrrColors.Surface)
            .background(glow)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

package app.tostrr.ui.checklist.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tostrr.R
import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.ui.theme.TostrrColors

/** Offered at the end of a level: going on to [next], which asks [questions] more. */
@Composable
internal fun ExtendCard(current: ChecklistLevel, next: ChecklistLevel, questions: Int, onExtend: () -> Unit) {
    val accent = TostrrColors.Accent
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(2.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                stringResource(R.string.checklist_extend_tag).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = accent,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(next.icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(next.titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(next.blurbRes), style = MaterialTheme.typography.bodyMedium, color = TostrrColors.Muted)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.checklist_extend_meta, questions, next.minutes - current.minutes),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(R.string.checklist_extend_button), trailing = Icons.Filled.KeyboardDoubleArrowRight, onClick = onExtend)
        }
    }
}

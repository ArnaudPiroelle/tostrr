package app.tostrr.ui.checklist.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tostrr.R
import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.ui.theme.TostrrColors

/** One level to pick before starting: its name, what it covers, and how long and how many questions it takes. */
@Composable
internal fun LevelOption(level: ChecklistLevel, questions: Int, selected: Boolean, onSelect: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) TostrrColors.Accent.copy(alpha = 0.08f) else TostrrColors.Surface,
        border = BorderStroke(2.dp, if (selected) TostrrColors.Accent else TostrrColors.Border),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = TostrrColors.Accent.copy(alpha = 0.12f), modifier = Modifier.size(40.dp)) {
                Icon(level.icon, contentDescription = null, tint = TostrrColors.Accent, modifier = Modifier.padding(8.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(level.titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(level.blurbRes), style = MaterialTheme.typography.bodyMedium, color = TostrrColors.Muted)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.checklist_level_meta, level.minutes, questions),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) TostrrColors.Accent else TostrrColors.Muted,
                )
            }
            RadioButton(selected = selected, onClick = null)
        }
    }
}

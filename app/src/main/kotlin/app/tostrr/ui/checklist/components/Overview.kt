package app.tostrr.ui.checklist.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.tostrr.R
import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.domain.checklist.DeliveryChecklist
import app.tostrr.domain.order.VehicleModel
import app.tostrr.ui.theme.TostrrColors

/** Before the checklist starts: what it is, and the level to start with, the quick one unless another is picked. */
@Composable
internal fun ColumnScope.Overview(model: VehicleModel, onStart: (ChecklistLevel) -> Unit, onCancel: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(ChecklistLevel.QUICK) }
    Header(tag = stringResource(R.string.checklist_tag_check), title = stringResource(R.string.checklist_title))
    Text(
        stringResource(R.string.checklist_intro),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = TostrrColors.Muted,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(R.string.checklist_choose_level),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    ChecklistLevel.entries.forEach { level ->
        LevelOption(
            level = level,
            questions = DeliveryChecklist.questionCount(model, level),
            selected = level == selected,
            onSelect = { selected = level },
        )
    }
    PrimaryButton(stringResource(R.string.checklist_start), onClick = { onStart(selected) })
    SecondaryButton(stringResource(R.string.common_cancel), onClick = onCancel)
}

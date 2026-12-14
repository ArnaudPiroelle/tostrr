package app.tostrr.ui.checklist.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import app.tostrr.domain.checklist.ChecklistLevel

/** The level's icon on its card: speed, going further, looking closely. */
internal val ChecklistLevel.icon: ImageVector
    get() = when (this) {
        ChecklistLevel.QUICK -> Icons.Filled.FastForward
        ChecklistLevel.COMPLETE -> Icons.Filled.RocketLaunch
        ChecklistLevel.THOROUGH -> Icons.Filled.Search
    }

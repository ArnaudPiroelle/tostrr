package app.tostrr.ui.checklist.components

import androidx.annotation.StringRes
import app.tostrr.R
import app.tostrr.domain.checklist.ChecklistLevel

@get:StringRes
internal val ChecklistLevel.titleRes: Int
    get() = when (this) {
        ChecklistLevel.QUICK -> R.string.checklist_level_quick
        ChecklistLevel.COMPLETE -> R.string.checklist_level_complete
        ChecklistLevel.THOROUGH -> R.string.checklist_level_thorough
    }

@get:StringRes
internal val ChecklistLevel.blurbRes: Int
    get() = when (this) {
        ChecklistLevel.QUICK -> R.string.checklist_level_quick_blurb
        ChecklistLevel.COMPLETE -> R.string.checklist_level_complete_blurb
        ChecklistLevel.THOROUGH -> R.string.checklist_level_thorough_blurb
    }

/** About how long the whole walk-through takes at this level, from the start. */
internal val ChecklistLevel.minutes: Int
    get() = when (this) {
        ChecklistLevel.QUICK -> 20
        ChecklistLevel.COMPLETE -> 40
        ChecklistLevel.THOROUGH -> 70
    }

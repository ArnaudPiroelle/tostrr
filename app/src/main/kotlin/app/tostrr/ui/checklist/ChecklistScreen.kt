package app.tostrr.ui.checklist

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tostrr.R
import app.tostrr.domain.checklist.Checklist
import app.tostrr.domain.checklist.ChecklistStep
import app.tostrr.ui.architecture.OnSideEffect
import app.tostrr.ui.architecture.watchAsState
import app.tostrr.ui.checklist.ChecklistViewModel.Action
import app.tostrr.ui.checklist.ChecklistViewModel.Phase
import app.tostrr.ui.checklist.ChecklistViewModel.SideEffect
import app.tostrr.ui.checklist.components.ConfirmDialog
import app.tostrr.ui.checklist.components.Overview
import app.tostrr.ui.checklist.components.QuestionStep
import app.tostrr.ui.checklist.components.Recap
import app.tostrr.ui.checklist.components.SectionIntro
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import java.io.File

@Composable
fun ChecklistScreen(
    orderReference: String,
    onClose: () -> Unit,
    viewModel: ChecklistViewModel = koinViewModel { parametersOf(orderReference) },
) {
    val state by viewModel.watchAsState()
    val editingQuestionId = state.editingQuestionId
    val scrollState = rememberScrollState()
    // Each new screen starts at its top, not where the previous one was scrolled to.
    val screenKey = when (val s = state.phase) {
        is Phase.InProgress -> s.checklist.cursor
        is Phase.Completed -> editingQuestionId
        else -> s
    }
    LaunchedEffect(screenKey) { scrollState.scrollTo(0) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmLock by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val reportTitle = stringResource(R.string.checklist_report_chooser)

    OnSideEffect(viewModel) { effect ->
        when (effect) {
            SideEffect.Deleted -> onClose()
            is SideEffect.OpenReport -> context.startActivity(reportIntent(context, effect.path, Intent.ACTION_VIEW, reportTitle))
            is SideEffect.ShareReport -> context.startActivity(reportIntent(context, effect.path, Intent.ACTION_SEND, reportTitle))
            else -> Unit
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_close)) }
            Text(stringResource(R.string.checklist_title), style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val s = state.phase) {
                Phase.Loading -> Unit
                is Phase.NotStarted -> Overview(s.model, onStart = { viewModel.handle(Action.OnStart(it)) }, onCancel = onClose)
                is Phase.InProgress -> {
                    val checklist = s.checklist
                    val cursor = checklist.cursor
                    when (val step = checklist.steps[cursor]) {
                        is ChecklistStep.SectionIntro -> SectionIntro(
                            section = step.section,
                            onStart = { viewModel.handle(Action.OnMoveTo(cursor + 1)) },
                            onOpenQuestion = { viewModel.handle(Action.OnMoveTo(checklist.stepIndexOf(it))) },
                            onBack = if (cursor > 0) ({ viewModel.handle(Action.OnMoveTo(cursor - 1)) }) else null,
                        )
                        is ChecklistStep.Question -> QuestionStep(
                            step = step,
                            saved = s.checklist.answers[step.question.id],
                            viewModel = viewModel,
                            onAnswer = { status, comment, photos, previous ->
                                viewModel.handle(Action.OnAnswer(cursor, step.question.id, status, comment, photos, previous))
                            },
                            onBack = { viewModel.handle(Action.OnMoveTo(cursor - 1)) },
                        )
                    }
                }
                is Phase.Completed -> {
                    val editing = editingQuestionId?.let { id ->
                        s.checklist.steps.getOrNull(s.checklist.stepIndexOf(id)) as? ChecklistStep.Question
                    }
                    if (editing != null) {
                        // Changing one answer of a finished checklist: saving or cancelling goes back to the recap.
                        QuestionStep(
                            step = editing,
                            saved = s.checklist.answers[editing.question.id],
                            viewModel = viewModel,
                            onAnswer = { status, comment, photos, previous ->
                                viewModel.handle(Action.OnSaveEdit(editing.question.id, status, comment, photos, previous))
                            },
                            onBack = { viewModel.handle(Action.OnCancelEdit) },
                            editing = true,
                        )
                        BackHandler { viewModel.handle(Action.OnCancelEdit) }
                    } else {
                        Recap(
                            s.checklist,
                            onEdit = { viewModel.handle(Action.OnReopen(0)) },
                            onExtend = { viewModel.handle(Action.OnExtend(it)) },
                            onEditQuestion = { viewModel.handle(Action.OnEditQuestion(it)) },
                            onLock = { confirmLock = true },
                            onOpenReport = { viewModel.handle(Action.OnOpenReport) },
                            onShareReport = { viewModel.handle(Action.OnShareReport) },
                            onDelete = { confirmDelete = true },
                            onClose = onClose,
                        )
                    }
                }
            }
        }
    }

    if (confirmLock) {
        ConfirmDialog(
            title = stringResource(R.string.checklist_lock_title),
            text = stringResource(R.string.checklist_lock_text),
            confirm = stringResource(R.string.checklist_lock_confirm),
            onConfirm = {
                confirmLock = false
                viewModel.handle(Action.OnLock)
            },
            onDismiss = { confirmLock = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.checklist_delete_title),
            text = stringResource(R.string.checklist_delete_text),
            confirm = stringResource(R.string.checklist_delete_confirm),
            onConfirm = {
                confirmDelete = false
                viewModel.handle(Action.OnDelete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Shows ([Intent.ACTION_VIEW]) or sends ([Intent.ACTION_SEND]) the PDF report through the app chooser. */
private fun reportIntent(context: Context, path: String, action: String, title: String): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
    val intent = Intent(action).apply {
        if (action == Intent.ACTION_SEND) {
            type = PDF
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
        } else {
            setDataAndType(uri, PDF)
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(intent, title)
}

private const val PDF = "application/pdf"

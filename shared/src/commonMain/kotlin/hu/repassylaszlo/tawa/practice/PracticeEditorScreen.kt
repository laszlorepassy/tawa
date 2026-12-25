@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * [removal] is below the form of a practice that exists already, and gets whether something in it is not saved. With
 * [addsReminder] such a form opens at its reminders, asking for the time of a new one.
 */
@Suppress("LongParameterList")
@Composable
fun PracticeEditorRoute(
    practiceId: Long?,
    onDone: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: PracticeEditorViewModel = tawaViewModel(),
    addsReminder: Boolean = false,
    removal: @Composable (isDirty: Boolean) -> Unit = {},
) {
    var hasInitialized by rememberSaveable(practiceId) { mutableStateOf(false) }
    LaunchedEffect(practiceId) {
        if (!hasInitialized) {
            if (practiceId == null) viewModel.startCreate() else viewModel.startEdit(practiceId)
            hasInitialized = true
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { onDone((it as PracticeEditorEvent.Saved).practiceId) }
    }
    val state by viewModel.uiState.collectAsState()
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val requestBack = { if (state.isDirty) showDiscardDialog = true else onBack() }

    BackHandler(enabled = !showDiscardDialog) { requestBack() }

    PracticeEditorScreen(
        state = state,
        actions = PracticeEditorActions(
            onNameChange = viewModel::onNameChange,
            onColorChange = viewModel::onColorChange,
            onNotesChange = viewModel::onNotesChange,
            onPracticeChange = viewModel::onPracticeChange,
            onSave = viewModel::save,
            onBackRequest = requestBack,
            onDiscardConfirm = {
                showDiscardDialog = false
                onBack()
            },
            onDiscardDismiss = { showDiscardDialog = false },
            onTemplate = viewModel::useTemplate,
        ),
        showDiscardDialog = showDiscardDialog,
        onSlotAction = viewModel::onSlotAction,
        // Only once the form is filled: before that it is an empty one.
        addsReminder = addsReminder && state.practiceId != null,
        footer = { if (practiceId != null) removal(state.isDirty) },
    )
}

/** [PracticeEditorScreen]'s other callbacks. */
data class PracticeEditorActions(
    val onNameChange: (String) -> Unit,
    val onColorChange: (Int) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onSave: () -> Unit,
    /** The close glyph; [PracticeEditorRoute] decides whether it asks first. */
    val onBackRequest: () -> Unit = {},
    val onDiscardConfirm: () -> Unit = {},
    val onDiscardDismiss: () -> Unit = {},
    val onPracticeChange: (PracticeAction) -> Unit = {},
    /** A template was chosen for a new practice, with its name. */
    val onTemplate: (PresetPractice, String) -> Unit = { _, _ -> },
)

@Suppress("LongParameterList")
@Composable
fun PracticeEditorScreen(
    state: PracticeEditorUiState,
    actions: PracticeEditorActions,
    onSlotAction: (SlotAction) -> Unit,
    showDiscardDialog: Boolean = false,
    addsReminder: Boolean = false,
    footer: @Composable () -> Unit = {},
) {
    val titleRes = if (state.practiceId == null) {
        Str.practice_editor_title_create
    } else {
        Str.practice_editor_title_edit
    }
    if (showDiscardDialog) {
        DiscardChangesDialog(onConfirm = actions.onDiscardConfirm, onDismiss = actions.onDiscardDismiss)
    }
    Scaffold(
        topBar = { PracticeEditorTopBar(titleRes, actions.onBackRequest) },
        bottomBar = { PracticeEditorSaveBar(actions.onSave) },
    ) { padding ->
        PracticeEditorForm(
            state = state,
            actions = actions,
            reminders = { ReminderSlotsSection(state.slots, onSlotAction, addsReminder) },
            footer = footer,
            modifier = Modifier.padding(padding),
        )
    }
}

/** The scrolling form itself. */
@Composable
private fun PracticeEditorForm(
    state: PracticeEditorUiState,
    actions: PracticeEditorActions,
    reminders: @Composable () -> Unit,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    ) {
        if (state.practiceId == null) {
            PracticeTemplates(onChoose = actions.onTemplate, modifier = Modifier.padding(bottom = Spacing.md))
        }
        // Holds which field had focus last, so a rotation gives it back.
        val focusedFieldId = rememberSaveable { mutableStateOf<String?>(null) }
        EditorNameField(
            name = state.name,
            onNameChange = actions.onNameChange,
            nameError = state.nameError,
            focusedFieldId = focusedFieldId,
        )
        val descriptionLabel = stringResource(Str.practice_editor_notes_label)
        FieldLabel(descriptionLabel, modifier = Modifier.padding(top = Spacing.xl))
        OutlinedTextField(
            value = state.notes,
            onValueChange = actions.onNotesChange,
            minLines = DESCRIPTION_MIN_LINES,
            modifier = Modifier
                .fillMaxWidth()
                .fieldLabel(descriptionLabel)
                .then(focusRestoring(FIELD_NOTES, focusedFieldId)),
        )
        PracticeSection(state = state, onPracticeChange = actions.onPracticeChange)
        PracticeColorPicker(selected = state.colorArgb, onColorChange = actions.onColorChange)
        reminders()
        footer()
    }
}

/** Save, below the form. A `bottomBar` has to leave room for the navigation bar and the keyboard itself. */
@Composable
private fun PracticeEditorSaveBar(onSave: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        PrimaryPillButton(text = stringResource(Str.practice_editor_save), onClick = onSave)
    }
}

@Composable
private fun PracticeEditorTopBar(titleRes: Str, onBack: () -> Unit) {
    ScreenTopBar(
        title = { Text(stringResource(titleRes)) },
        navigationIcon = TawaIcons.Close,
        navigationLabel = stringResource(Str.action_back),
        onNavigate = onBack,
    )
}

/** Asked when the form would be left with changes in it. */
@Composable
private fun DiscardChangesDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.practice_editor_discard_title)) },
        text = { Text(stringResource(Str.practice_editor_discard_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Str.practice_editor_discard_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) }
        },
    )
}

private const val FIELD_NAME = "name"
private const val FIELD_NOTES = "notes"

/** One line that grows while typing, up to `maxLines`. */
private const val DESCRIPTION_MIN_LINES = 2

@Composable
private fun focusRestoring(fieldId: String, focusedFieldId: MutableState<String?>): Modifier {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (focusedFieldId.value == fieldId) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    return Modifier
        .focusRequester(focusRequester)
        .onFocusChanged { if (it.isFocused) focusedFieldId.value = fieldId }
}

@Composable
private fun EditorNameField(
    name: String,
    onNameChange: (String) -> Unit,
    nameError: Boolean,
    focusedFieldId: MutableState<String?>,
) {
    val label = stringResource(Str.practice_editor_name_label)
    FieldLabel(label)
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        isError = nameError,
        supportingText = if (nameError) {
            { Text(stringResource(Str.practice_editor_name_error)) }
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .fieldLabel(label)
            .then(focusRestoring(FIELD_NAME, focusedFieldId)),
    )
}

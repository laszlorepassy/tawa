package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.time.LocalDate

/** The Mantras screen: every mantra collection, to look at, count and arrange. */
@Composable
fun MantrasRoute(onEdit: (Long) -> Unit, viewModel: MantrasViewModel = tawaViewModel()) {
    val mantras by viewModel.mantras.collectAsState()
    val added by viewModel.added.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val texts = currentTexts()
    LaunchedEffect(added) {
        val shown = added ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = texts.plural(Plural.mantras_added, shown.malas, shown.malas),
            actionLabel = texts.get(Str.mantras_undo),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(shown)
        viewModel.forget(shown)
    }
    val actions = MantraActions(
        onAdd = viewModel::add,
        onSetDay = viewModel::setDay,
        onSetTotal = viewModel::setTotal,
        onCount = viewModel::count,
        onStepBack = viewModel::stepBack,
        onReorder = viewModel::reorder,
        onCreate = viewModel::create,
        onEdit = onEdit,
        onDelete = viewModel::delete,
    )
    MantrasScreen(mantras ?: return, actions, snackbar)
}

/** [MantrasScreen]'s callbacks. The numbers are practice ids, then malas or the colour. */
data class MantraActions(
    val onAdd: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
    val onSetDay: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
    val onSetTotal: (Long, Int) -> Unit = { _, _ -> },
    val onCount: (Long) -> Unit = {},
    val onStepBack: (Long) -> Unit = {},
    val onReorder: (List<Long>) -> Unit = {},
    val onCreate: (String, Int) -> Unit = { _, _ -> },
    val onEdit: (Long) -> Unit = {},
    /** Called only after the user has confirmed. */
    val onDelete: (Long) -> Unit = {},
)

@Composable
fun MantrasScreen(
    mantras: List<MantraStats>,
    actions: MantraActions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var countingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showsDays by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val counting = mantras.firstOrNull { it.practiceId == countingId }
    if (counting == null) {
        MantraListScreen(mantras, actions, onOpenCounter = { countingId = it }, listState, snackbar)
    } else if (showsDays) {
        MantraDaysScreen(
            mantra = counting,
            onSetDay = { date, malas -> actions.onSetDay(counting.practiceId, date, malas) },
            onBack = { showsDays = false },
        )
    } else {
        MantraCounterScreen(
            mantra = counting,
            onCount = { actions.onCount(counting.practiceId) },
            onStepBack = { actions.onStepBack(counting.practiceId) },
            onOpenDays = { showsDays = true },
            onBack = { countingId = null },
        )
    }
}

@Composable
private fun MantraListScreen(
    mantras: List<MantraStats>,
    actions: MantraActions,
    onOpenCounter: (Long) -> Unit,
    listState: LazyListState,
    snackbar: SnackbarHostState,
) {
    var ordering by rememberSaveable { mutableStateOf(false) }
    var question by remember { mutableStateOf<MantraQuestion?>(null) }
    BackHandler(enabled = ordering) { ordering = false }
    question?.let { MantraQuestionDialog(it, mantras, actions, onClose = { question = null }) }
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_mantras)) {
                if (ordering || mantras.size > 1) {
                    TextButton(onClick = { ordering = !ordering }) {
                        Text(stringResource(if (ordering) Str.mantras_order_done else Str.mantras_order))
                    }
                }
            }
        },
        floatingActionButton = {
            if (!ordering) {
                FloatingActionButton(onClick = { question = MantraQuestion.New }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(Str.mantras_new))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                mantras.isEmpty() -> StatisticsEmptyText(stringResource(Str.mantras_empty))
                ordering -> MantraOrderList(mantras, actions.onReorder)
                else -> MantraList(mantras, listState, actions, onOpenCounter, onAsk = { question = it })
            }
        }
    }
}

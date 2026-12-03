package app.kbzhulik.ui.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.NutrientOutline
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.topLevelContentPadding

@Composable
fun DiaryRoute(viewModel: DiaryViewModel, onAdd: (date: String) -> Unit, onEdit: (entryId: String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    DiaryScreen(
        state = state,
        onPrevDay = { viewModel.shiftDate(-1) },
        onNextDay = { viewModel.shiftDate(1) },
        onPickDate = viewModel::setDate,
        onToday = viewModel::goToday,
        onAdd = { onAdd(state.date) },
        onEdit = onEdit,
        onRequestDelete = viewModel::requestDelete,
        onCancelDelete = viewModel::cancelDelete,
        onConfirmDelete = viewModel::confirmDelete,
        onPickWeight = viewModel::pickWeight,
        onRetry = viewModel::retry,
    )
}

@Composable
fun DiaryScreen(
    state: DiaryUiState,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onPickDate: (String) -> Unit,
    onToday: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: (DiaryEntry) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onPickWeight: (Double) -> Unit,
    onRetry: () -> Unit,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val prevDay = rememberUpdatedState(onPrevDay)
    val nextDay = rememberUpdatedState(onNextDay)

    LazyColumn(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val threshold = 64.dp.toPx()
                var total = 0f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            total >= threshold -> prevDay.value()
                            total <= -threshold -> nextDay.value()
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f },
                    onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                )
            },
        contentPadding = topLevelContentPadding(),
    ) {
        item {
            // Касание 48 dp добавляет слой ввода, а не высота ряда: иначе капсула снова стала бы 48 dp.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.diary_prev_day))
                    }
                    OutlinedButton(
                        onClick = { showPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = CapsuleButtonHeight)
                            .semantics { heading() },
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(
                            DateKeys.formatNumeric(state.date),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            softWrap = true,
                        )
                    }
                    IconButton(onClick = onNextDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.diary_next_day))
                    }
                }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = TodayRowGap),
                horizontalArrangement = Arrangement.Center,
            ) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    SecondaryButton(
                        stringResource(R.string.diary_today),
                        onToday,
                        enabled = state.date != state.today,
                        compact = true,
                    )
                }
            }
        }
        when {
            state.loadFailed -> item { ErrorWithRetry(R.string.diary_read_error, onRetry) }
            !state.dayReady -> item { CenteredMessage(stringResource(R.string.loading)) }
            else -> dayContent(state, onAdd, onEdit, onRequestDelete, onPickWeight)
        }
    }

    if (showPicker) {
        DateDialog(
            current = state.date,
            onDismiss = { showPicker = false },
            onSelected = {
                showPicker = false
                onPickDate(it)
            },
        )
    }
    state.pendingDelete?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.delete_entry_title),
            confirmLabel = stringResource(R.string.delete),
            danger = true,
            busy = state.busy,
            onConfirm = onConfirmDelete,
            onDismiss = onCancelDelete,
        ) { Text(stringResource(R.string.delete_entry_message, entry.nameSnapshot)) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.dayContent(
    state: DiaryUiState,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: (DiaryEntry) -> Unit,
    onPickWeight: (Double) -> Unit,
) {
    item {
        NutrientTotals(Nutrition.summarize(state.entries))
    }
    item {
        PrimaryButton(
            stringResource(R.string.diary_add_food),
            onAdd,
            modifier = Modifier.padding(top = DiaryItemGap),
            compact = true,
        )
    }
    if (state.entries.isEmpty()) {
        item { CenteredMessage(stringResource(R.string.diary_empty), Modifier.padding(top = DiaryItemGap)) }
    }
    state.deleteError?.let { error ->
        item {
            Text(
                stringResource(error),
                modifier = Modifier.padding(top = DiaryItemGap),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    items(state.entries, key = { it.id }) { entry ->
        Box(Modifier.padding(top = DiaryItemGap)) { EntryCard(entry, onEdit, onRequestDelete) }
    }
    item {
        Box(Modifier.padding(top = DiaryItemGap)) {
            WeightCard(
                kg = state.storedWeightKg,
                errorRes = state.weightError,
                onPick = onPickWeight,
            )
        }
    }
}

@Composable
private fun EntryCard(entry: DiaryEntry, onEdit: (String) -> Unit, onDelete: (DiaryEntry) -> Unit) {
    val grams = stringResource(R.string.grams_value, Format.grams(entry.portionGrams))
    AppCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = { onEdit(entry.id) })
                    .semantics(mergeDescendants = true) {}
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    Modifier.padding(end = 32.dp).heightIn(min = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(entry.nameSnapshot, style = MaterialTheme.typography.titleMedium)
                    Text(grams, style = MaterialTheme.typography.bodyMedium)
                }
                NutrientOutline(Nutrition.entry(entry))
            }
            IconButton(
                onClick = { onDelete(entry) },
                modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun WeightCard(kg: Double?, errorRes: Int?, onPick: (Double) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clickable { open = true }.padding(16.dp).heightIn(min = 48.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.weight_label), style = MaterialTheme.typography.titleMedium)
            Text(
                kg?.let(Format::inputNumber) ?: stringResource(R.string.weight_empty),
                style = MaterialTheme.typography.headlineSmall,
                color = if (kg == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            errorRes?.let {
                Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (open) {
        WeightPickerSheet(
            initial = kg?.let(BodyWeight::partsOf) ?: BodyWeight.default,
            onDismiss = { open = false },
            onConfirm = {
                open = false
                onPick(it)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(current: String, onDismiss: () -> Unit, onSelected: (String) -> Unit) {
    // DatePicker работает в UTC-полночь выбранного календарного дня.
    val initial = DateKeys.toEpochDay(current)?.times(MILLIS_PER_DAY)
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) onSelected(DateKeys.fromEpochDay(Math.floorDiv(millis, MILLIS_PER_DAY)))
                    else onDismiss()
                },
            ) { Text(stringResource(R.string.diary_pick_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        shape = MaterialTheme.shapes.extraLarge,
    ) { DatePicker(state = pickerState) }
}

private const val MILLIS_PER_DAY = 86_400_000L

/** Половина прежних 12 dp: только над «Сегодня» и под ней. */
private val TodayRowGap = 6.dp

/** Между итогами, карточками и остальными элементами списка. */
private val DiaryItemGap = 12.dp

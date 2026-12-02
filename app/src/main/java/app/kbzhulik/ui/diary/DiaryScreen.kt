package app.kbzhulik.ui.diary

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.nutrientLine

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
        onWeightInput = viewModel::onWeightInput,
        onSaveWeight = viewModel::saveWeight,
        onClearWeight = viewModel::clearWeight,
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
    onWeightInput: (String) -> Unit,
    onSaveWeight: () -> Unit,
    onClearWeight: () -> Unit,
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
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevDay, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.diary_prev_day))
                }
                OutlinedButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(state.date) }
                IconButton(onClick = onNextDay, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.diary_next_day))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    DateKeys.formatLong(state.date),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    SecondaryButton(stringResource(R.string.diary_today), onToday, enabled = state.date != state.today)
                }
            }
        }
        when {
            state.loadFailed -> item { ErrorWithRetry(R.string.diary_read_error, onRetry) }
            !state.dayReady -> item { CenteredMessage(stringResource(R.string.loading)) }
            else -> dayContent(state, onAdd, onEdit, onRequestDelete, onWeightInput, onSaveWeight, onClearWeight)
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
    onWeightInput: (String) -> Unit,
    onSaveWeight: () -> Unit,
    onClearWeight: () -> Unit,
) {
    item {
        val totals = Nutrition.summarize(state.entries)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalCell(R.string.total_kcal, Format.kcal(totals.kcal))
            TotalCell(R.string.total_protein, Format.macro(totals.protein))
            TotalCell(R.string.total_fat, Format.macro(totals.fat))
            TotalCell(R.string.total_carbs, Format.macro(totals.carbs))
        }
    }
    item { PrimaryButton(stringResource(R.string.diary_add_food), onAdd) }
    if (state.entries.isEmpty()) {
        item { CenteredMessage(stringResource(R.string.diary_empty)) }
    }
    state.deleteError?.let { error ->
        item { Text(stringResource(error), color = MaterialTheme.colorScheme.error) }
    }
    items(state.entries, key = { it.id }) { entry -> EntryCard(entry, onEdit, onRequestDelete) }
    item {
        WeightCard(
            input = state.weightInput,
            errorRes = state.weightError,
            statusRes = state.weightStatus,
            canClear = state.storedWeightKg != null || state.weightInput.isNotBlank(),
            onInput = onWeightInput,
            onSave = onSaveWeight,
            onClear = onClearWeight,
        )
    }
}

@Composable
private fun RowScope.TotalCell(labelRes: Int, value: String) {
    Card(
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun EntryCard(entry: DiaryEntry, onEdit: (String) -> Unit, onDelete: (DiaryEntry) -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.nameSnapshot, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.grams_value, Format.inputNumber(entry.portionGrams)))
            Text(nutrientLine(Nutrition.entry(entry)), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.edit), { onEdit(entry.id) })
                TextButton(onClick = { onDelete(entry) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun WeightCard(
    input: String,
    errorRes: Int?,
    statusRes: Int?,
    canClear: Boolean,
    onInput: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                label = stringResource(R.string.weight_label),
                value = input,
                onValueChange = onInput,
                errorRes = errorRes,
                keyboardType = KeyboardType.Decimal,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.save), onSave)
                if (canClear) TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.weight_clear)) }
            }
            statusRes?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        }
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
    ) { DatePicker(state = pickerState) }
}

private const val MILLIS_PER_DAY = 86_400_000L

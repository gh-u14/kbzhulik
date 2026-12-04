package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.NutrientOutline
import app.kbzhulik.ui.common.PrimaryButton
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
        onStatistics = {},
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
    onStatistics: () -> Unit,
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
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = DiaryItemGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onStatistics) {
                        Icon(StatisticsIcon, contentDescription = stringResource(R.string.diary_statistics))
                    }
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
                    TodaySquare(
                        day = DateKeys.dayOfMonth(state.today),
                        enabled = state.date != state.today,
                        onClick = onToday,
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
        DayTotalsRow(
            nutrients = Nutrition.summarize(state.entries),
            weightKg = state.storedWeightKg,
            weightErrorRes = state.weightError,
            onPickWeight = onPickWeight,
        )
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
}

/**
 * Итоги дня и вес тела одним рядом.
 * [onNutrientsClick] — одна область на четырёх плашках КБЖУ.
 * Пока его нет, эти плашки не кнопка: без роли и без ripple.
 * Дневник параметр не задаёт.
 */
@Composable
private fun DayTotalsRow(
    nutrients: Nutrients,
    weightKg: Double?,
    weightErrorRes: Int?,
    onPickWeight: (Double) -> Unit,
    onNutrientsClick: (() -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val empty = stringResource(R.string.value_unavailable)
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = SummaryGap
            val cellWidth = (maxWidth - gap * 4) / 5
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                Row(
                    modifier = if (onNutrientsClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onNutrientsClick)
                    } else {
                        Modifier
                    },
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    SummaryCell(R.string.total_kcal, Format.kcal(nutrients.kcal), Modifier.width(cellWidth))
                    SummaryCell(R.string.diary_total_protein_short, Format.macro(nutrients.protein), Modifier.width(cellWidth))
                    SummaryCell(R.string.diary_total_fat_short, Format.macro(nutrients.fat), Modifier.width(cellWidth))
                    SummaryCell(R.string.diary_total_carbs_short, Format.macro(nutrients.carbs), Modifier.width(cellWidth))
                }
                SummaryCell(
                    R.string.diary_body_mass,
                    weightKg?.let(Format::inputNumber) ?: empty,
                    Modifier.width(cellWidth),
                    onClick = { open = true },
                )
            }
        }
        weightErrorRes?.let { error ->
            Text(
                stringResource(error),
                modifier = Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    if (open) {
        WeightPickerSheet(
            initial = weightKg?.let(BodyWeight::partsOf) ?: BodyWeight.default,
            onDismiss = { open = false },
            onConfirm = {
                open = false
                onPickWeight(it)
            },
        )
    }
}

@Composable
private fun SummaryCell(
    @StringRes labelRes: Int,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.small
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    val cellModifier = modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
    if (onClick != null) {
        Card(onClick = onClick, modifier = cellModifier, shape = shape, colors = colors) {
            SummaryCellText(labelRes, value)
        }
    } else {
        Card(modifier = cellModifier, shape = shape, colors = colors) {
            SummaryCellText(labelRes, value)
        }
    }
}

@Composable
private fun SummaryCellText(@StringRes labelRes: Int, value: String) {
    Column(
        Modifier.padding(horizontal = 4.dp, vertical = 8.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SummaryFittingText(value, MaterialTheme.typography.titleLarge)
        SummaryFittingText(stringResource(labelRes), MaterialTheme.typography.labelSmall)
    }
}

/** Длинное число сжимается в одну строку и не раздвигает соседние плашки. */
@Composable
private fun SummaryFittingText(text: String, style: TextStyle) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth(),
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6, maxFontSize = style.fontSize),
    )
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
private fun TodaySquare(day: String, enabled: Boolean, onClick: () -> Unit) {
    val today = stringResource(R.string.diary_today)
    val style = MaterialTheme.typography.labelLarge
    val measured = rememberTextMeasurer().measure(day, style, maxLines = 1)
    val side = with(LocalDensity.current) {
        val text = maxOf(measured.size.width, measured.size.height).toDp()
        maxOf(CapsuleButtonHeight, text + 8.dp)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(side),
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(
            day,
            style = style,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clearAndSetSemantics { contentDescription = today },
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

/** Между шапкой, итогами, карточками и остальными элементами списка. */
private val DiaryItemGap = 12.dp

/** Зазор между пятью плашками итогов и веса. */
private val SummaryGap = 8.dp

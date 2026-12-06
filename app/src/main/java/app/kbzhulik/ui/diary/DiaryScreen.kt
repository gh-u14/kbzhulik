package app.kbzhulik.ui.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.SummaryCellText
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.topLevelContentPadding
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun DiaryRoute(viewModel: DiaryViewModel, onAdd: (date: String) -> Unit, onEdit: (entryId: String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Обновляем уже при появлении под уходящей формой, сохраняя прежние данные до ответа.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }
    val compactCards by LocalContext.current.appContainer.themePreferences.compactCards.collectAsStateWithLifecycle()
    DiaryScreen(
        compactCards = compactCards,
        state = state,
        onPrepare = viewModel::prepare,
        onPickDate = viewModel::setDate,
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
    compactCards: Boolean,
    onPrepare: suspend (String) -> Unit,
    onPickDate: (String) -> Unit,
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
    val slider = rememberDaySlider(state.date, onPrepare, onPickDate)
    val listBottom = topLevelContentPadding().calculateBottomPadding()
    val density = LocalDensity.current
    // Строка даты прозрачна: стекло и размытие рисует шапка страницы на всю ширину до системной строки.
    PinnedDiaryHeader(header = {
        // Касание 48 dp добавляет слой ввода, а не высота ряда: иначе капсула снова стала бы 48 dp.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                    .padding(start = AppSpacing.screen, end = AppSpacing.screen, top = AppSpacing.screen, bottom = DiaryItemGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onStatistics) {
                    Icon(AppIcons.ChartColumn, contentDescription = stringResource(R.string.diary_statistics))
                }
                IconButton(onClick = { slider.go(DateKeys.shift(state.date, -1)) }) {
                    Icon(AppIcons.ChevronLeft, contentDescription = stringResource(R.string.diary_prev_day))
                }
                OutlinedButton(
                    onClick = { if (!slider.animating) showPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = CapsuleButtonHeight)
                        .semantics { heading() },
                    shape = CapsuleShape,
                ) {
                    Text(
                        DateKeys.formatNumeric(state.date),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        softWrap = true,
                    )
                }
                IconButton(onClick = { slider.go(DateKeys.shift(state.date, 1)) }) {
                    Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.diary_next_day))
                }
                TodaySquare(
                    day = DateKeys.dayOfMonth(state.today),
                    enabled = state.date != state.today,
                    onClick = { slider.go(DateKeys.today()) },
                )
            }
        }
    }) { dateHeight ->
        DayPages(slider, Modifier.fillMaxSize()) { date ->
            val page = state.pages[date]
            val hasEntries = page != null && !page.loadFailed && page.entries.isNotEmpty()
            val listState = rememberLazyListState()
            val hazeState = rememberHazeState()
            val blurIntensity by remember(hasEntries, density) {
                derivedStateOf {
                    diaryHeaderBlurIntensity(
                        hasEntries = hasEntries,
                        firstVisibleItemIndex = listState.firstVisibleItemIndex,
                        firstVisibleOffsetDp = with(density) {
                            listState.firstVisibleItemScrollOffset.toDp().value
                        },
                    )
                }
            }
            PinnedDiaryHeader(
                hazeState = hazeState,
                blurIntensity = blurIntensity,
                containerColor = Color.Transparent,
                header = {
                    Box(Modifier.fillMaxWidth().padding(top = dateHeight).padding(horizontal = AppSpacing.screen)) {
                        if (page != null && !page.loadFailed) {
                            DayTotalsRow(
                                nutrients = remember(page.entries) { Nutrition.summarize(page.entries) },
                                weightKg = page.storedWeightKg,
                                weightErrorRes = page.weightError,
                                onPickWeight = onPickWeight,
                            )
                        }
                    }
                },
            ) { headerHeight ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                    contentPadding = PaddingValues(
                        start = AppSpacing.screen, top = headerHeight, end = AppSpacing.screen, bottom = listBottom,
                    ),
                ) {
                    when {
                        page == null -> item { CenteredMessage(stringResource(R.string.loading)) }
                        page.loadFailed -> item { ErrorWithRetry(R.string.diary_read_error, onRetry) }
                        else -> dayContent(page, compactCards, onAdd, onEdit, onRequestDelete)
                    }
                }
            }
        }
    }

    if (showPicker) {
        DateDialog(
            current = state.date,
            onDismiss = { showPicker = false },
            onSelected = {
                showPicker = false
                slider.go(it)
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

/**
 * Scaffold измеряет шапку до размещения списка в том же кадре.
 * Прозрачная Surface не пропускает касания к записям даже в промежутках между кнопками.
 * При [hazeState] подложка на всю ширину размывает только источник за шапкой; текст и плашки остаются резкими.
 */
@Composable
private fun PinnedDiaryHeader(
    hazeState: HazeState? = null,
    blurIntensity: Float = 0f,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    header: @Composable () -> Unit,
    content: @Composable (Dp) -> Unit,
) {
    val glass = MaterialTheme.colorScheme.surface.copy(alpha = HeaderGlassAlpha)
    val hazeStyle = remember(glass) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(glass)),
            blurRadius = HeaderBlurRadius,
            noiseFactor = 0f,
            fallbackTint = HazeTint(glass),
        )
    }
    Scaffold(
        containerColor = containerColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                modifier = if (hazeState != null) {
                    Modifier.hazeEffect(state = hazeState, style = hazeStyle) {
                        alpha = blurIntensity
                        blurEnabled = blurIntensity > 0f
                    }
                } else {
                    Modifier
                },
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                content = header,
            )
        },
    ) { measured -> content(measured.calculateTopPadding()) }
}

private fun androidx.compose.foundation.lazy.LazyListScope.dayContent(
    state: DayPage,
    compactCards: Boolean,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: (DiaryEntry) -> Unit,
) {
    item {
        PrimaryButton(
            stringResource(R.string.diary_add_food),
            onAdd,
            modifier = Modifier.padding(top = DiaryItemGap - PinnedSummaryGap),
            compact = true,
        )
    }
    if (state.entries.isEmpty() && state.deleteError == null) {
        item {
            CenteredMessage(
                stringResource(R.string.diary_empty),
                Modifier.padding(top = DiaryItemGap),
                icon = AppIcons.Notebook,
            )
        }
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
        Box(Modifier.padding(top = DiaryItemGap)) {
            EntryCard(
                name = entry.nameSnapshot,
                grams = entry.portionGrams,
                nutrients = Nutrition.entry(entry),
                compact = compactCards,
                onEdit = { onEdit(entry.id) },
                onDelete = { onRequestDelete(entry) },
            )
        }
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
    Column(Modifier.fillMaxWidth().padding(bottom = PinnedSummaryGap)) {
        DaySummary(nutrients, weightKg, onWeightClick = { open = true }, onNutrientsClick = onNutrientsClick)
        weightErrorRes?.let { error ->
            Text(
                stringResource(error),
                modifier = Modifier.padding(top = AppSpacing.related),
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
internal fun DaySummary(
    nutrients: Nutrients,
    weightKg: Double?,
    onWeightClick: (() -> Unit)? = null,
    onNutrientsClick: (() -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - SummaryGap * 4) / 5
        val chip = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = SummaryChipAlpha)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SummaryGap)) {
            val totals = Modifier.weight(1f)
            NutrientTotals(
                nutrients,
                if (onNutrientsClick == null) totals else
                    totals.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onNutrientsClick),
                containerColor = chip,
            )
            val shape = MaterialTheme.shapes.small
            val colors = CardDefaults.cardColors(containerColor = chip)
            val cell = Modifier.width(cellWidth).heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
            val mass: @Composable () -> Unit = {
                SummaryCellText(
                    R.string.diary_body_mass,
                    weightKg?.let(Format::inputNumber) ?: stringResource(R.string.value_unavailable),
                    MaterialTheme.colorScheme.outline,
                )
            }
            if (onWeightClick == null) {
                Card(modifier = cell, shape = shape, colors = colors) { mass() }
            } else {
                Card(onClick = onWeightClick, modifier = cell, shape = shape, colors = colors) { mass() }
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
        maxOf(CapsuleButtonHeight, text + AppSpacing.group)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(side),
        shape = MaterialTheme.shapes.extraSmall,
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
private val DiaryItemGap = AppSpacing.cards

/** Неподвижная половина зазора между итогами и кнопкой. */
private val PinnedSummaryGap = AppSpacing.pinnedHeaderGap

/** Зазор между пятью плашками итогов и веса. */
private val SummaryGap = AppSpacing.group

/** Радиус размытия шапки — как у нижней капсулы. */
private val HeaderBlurRadius = 20.dp

/** Непрозрачность подложки `surface` при полной интенсивности (75–85 %). */
private const val HeaderGlassAlpha = 0.80f

/** Смещение списка, с которого интенсивность размытия достигает 100 %. */
private const val HeaderBlurFullScrollDp = 32f

/** Лёгкая прозрачность плашек КБЖУ и массы над стеклом шапки. */
private const val SummaryChipAlpha = 0.88f

/**
 * Интенсивность размытия шапки по смещению первого элемента списка.
 * Пустой день — всегда 0. После ухода первого элемента — 1.
 * Между 0 и 32 dp растёт линейно (0 / 8 / 16 / 24 / 32 → 0 / 25 / 50 / 75 / 100 %).
 */
internal fun diaryHeaderBlurIntensity(
    hasEntries: Boolean,
    firstVisibleItemIndex: Int,
    firstVisibleOffsetDp: Float,
): Float {
    if (!hasEntries) return 0f
    if (firstVisibleItemIndex > 0) return 1f
    return (firstVisibleOffsetDp / HeaderBlurFullScrollDp).coerceIn(0f, 1f)
}

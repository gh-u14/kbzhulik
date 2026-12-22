package app.kbzhulik.ui.diary

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.labels
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.appContainer
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.CalendarMark
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.Format
import androidx.compose.ui.platform.LocalWindowInfo
import app.kbzhulik.domain.GoalAssessment
import app.kbzhulik.domain.GoalStatus
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.LongMotionMillis
import app.kbzhulik.ui.StandardMotionMillis
import app.kbzhulik.ui.DiaryLoadingDelayMillis
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SummaryCellText
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.topLevelContentPadding
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@Composable
fun DiaryRoute(
    viewModel: DiaryViewModel,
    onFoodStatistics: (FoodKind, String) -> Unit,
    onStatistics: (String) -> Unit,
    onGoals: (String) -> Unit,
    onAdd: (date: String) -> Unit,
    onEdit: (entryId: String) -> Unit,
    onRepeat: (List<String>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, state.today) {
        val now = java.time.ZonedDateTime.now()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        delay(java.time.Duration.between(now, midnight).toMillis() + 1)
        viewModel.updateToday()
    }
    ReportDrawnWhen { state.pages[state.date] != null }
    val view = LocalView.current
    val preferences = LocalContext.current.appContainer.themePreferences
    var deleteFeedback by remember { mutableStateOf(false) }
    if (deleteFeedback && state.pendingDelete == null && LocalWindowInfo.current.isWindowFocused) {
        LaunchedEffect(view) {
            deleteFeedback = false
            view.haptic(HapticEvent.Goal)
        }
    }
    val goalSigns by preferences.goalSigns.collectAsStateWithLifecycle()
    val goalLines by preferences.goalLines.collectAsStateWithLifecycle()
    val showLabels by preferences.showFoodLabels.collectAsStateWithLifecycle()
    val compactCards by preferences.compactCards.collectAsStateWithLifecycle()
    DiaryScreen(
        compactCards = compactCards,
        showLabels = showLabels,
        goalLines = goalLines,
        goalSigns = goalSigns,
        state = state,
        onPrepare = viewModel::prepare,
        onPickDate = { if (viewModel.setDate(it)) view.haptic(HapticEvent.Day) },
        calendarMarks = viewModel::calendarMarks,
        onFoodStatistics = onFoodStatistics,
        onStatistics = { onStatistics(state.date) },
        onGoals = onGoals,
        onAdd = { onAdd(state.date) },
        onEdit = onEdit,
        onRepeat = onRepeat,
        onRequestDelete = viewModel::requestDelete,
        onCancelDelete = viewModel::cancelDelete,
        onConfirmDelete = { viewModel.confirmDelete { deleteFeedback = true } },
        onPickWeight = viewModel::pickWeight,
        onRetry = viewModel::retry,
    )
}

/** Меняем шапку только при входе и выходе. Правки набора сразу обновляют текущий слой. */
@Composable
private fun SelectionHeader(
    count: Int?,
    content: @Composable (Int?) -> Unit,
) {
    AnimatedContent(
        targetState = count,
        contentKey = { it != null },
        transitionSpec = {
            (fadeIn(tween(LongMotionMillis)) togetherWith fadeOut(tween(LongMotionMillis))).using(null)
        },
        label = "DiarySelection",
    ) { value -> content(value) }
}

@Composable
fun DiaryScreen(
    state: DiaryUiState,
    compactCards: Boolean,
    onPrepare: suspend (String) -> Unit,
    onPickDate: (String) -> Unit,
    calendarMarks: (YearMonth, String) -> Flow<Map<String, CalendarMark>>,
    onStatistics: () -> Unit,
    onGoals: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: (DiaryEntry) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onPickWeight: (Double) -> Unit,
    onRetry: () -> Unit,
    goalLines: Boolean = true,
    goalSigns: Boolean = true,
    showLabels: Boolean = true,
    onFoodStatistics: (FoodKind, String) -> Unit = { _, _ -> },
    onRepeat: (List<String>) -> Unit = {},
) {
    var selection by rememberSaveable(state.date) { mutableStateOf(listOf<String>()) }
    val entries = state.pages[state.date]?.entries.orEmpty()
    val selected = remember(entries, selection) {
        val ids = selection.toSet()
        entries.filter { it.id in ids }
    }
    val selectedIds = remember(selected) { selected.map { it.id }.toSet() }
    val selectionCount = selected.size.takeIf { it > 0 }
    val selecting = selectionCount != null
    BackHandler(enabled = selecting) { selection = emptyList() }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val slider = rememberDaySlider(state.date, onPrepare, onPickDate)
    val listBottom = topLevelContentPadding().calculateBottomPadding()
    val density = LocalDensity.current
    // Строка даты прозрачна: стекло и размытие рисует шапка страницы на всю ширину до системной строки.
    PinnedDiaryHeader(header = {
        // Оба режима резервируют место для двух строк действия при крупном шрифте.
        val dateStyle = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
        )
        val actionStyle = MaterialTheme.typography.labelLarge
        val rowHeight = with(density) {
            maxOf(CapsuleButtonHeight, actionStyle.lineHeight.toDp() * 2)
        }
        // Касание 48 dp добавляет слой ввода, а не высота ряда: иначе капсула снова стала бы 48 dp.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            SelectionHeader(selectionCount) { count ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                        .padding(start = AppSpacing.screen, end = AppSpacing.screen, top = AppSpacing.screen, bottom = DiaryItemGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (count != null) {
                        IconButton(onClick = { selection = emptyList() }) {
                            Icon(AppIcons.X, stringResource(R.string.cancel))
                        }
                        PrimaryButton(
                            stringResource(R.string.repeat_today),
                            {
                                if (selecting && !slider.animating) {
                                    selection = emptyList()
                                    onRepeat(selected.map { it.id })
                                }
                            },
                            modifier = Modifier.weight(1f).height(rowHeight),
                            compact = true,
                        )
                        return@Row
                    }
                    IconButton(onClick = { if (!selecting && !slider.animating) onStatistics() }) {
                        Icon(AppIcons.ChartColumn, contentDescription = stringResource(R.string.diary_statistics))
                    }
                    IconButton(onClick = { if (!selecting) slider.go(DateKeys.shift(state.date, -1)) }) {
                        Icon(AppIcons.ChevronLeft, contentDescription = stringResource(R.string.diary_prev_day))
                    }
                    OutlinedButton(
                        onClick = { if (!selecting && !slider.animating) showPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(rowHeight)
                            .semantics { heading() },
                        shape = CapsuleShape,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                        Text(
                            DateKeys.formatNumeric(state.date),
                            style = dateStyle,
                            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = dateStyle.fontSize),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    IconButton(onClick = { if (!selecting) slider.go(DateKeys.shift(state.date, 1)) }) {
                        Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.diary_next_day))
                    }
                    TodaySquare(
                        day = DateKeys.dayOfMonth(state.today),
                        enabled = state.date != state.today,
                        onClick = { if (!selecting) slider.go(DateKeys.today()) },
                    )
                }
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
                            val selectionHere = selecting && date == state.date
                            val shown = if (selectionHere) selected else page.entries
                            val totals = remember(shown) { Nutrition.summarize(shown) }
                            val statuses = remember(shown, page.goals, state.today, date, goalSigns, selectionHere) {
                                if (!goalSigns || selectionHere) null else page.goals.mapValues { (metric, condition) ->
                                    GoalAssessment.status(condition, metric.valueIn(totals), page.entries.isNotEmpty(), date < state.today)
                                }
                            }
                            DayTotalsRow(
                                nutrients = totals,
                                statuses = statuses,
                                selectionCount = selectionCount.takeIf { selectionHere },
                                goals = if (goalLines && !selectionHere) page.goals else emptyMap(),
                                animateTotals = page.animateTotals && date == state.date && slider.target == date,
                                weightKg = page.storedWeightKg,
                                weightErrorRes = page.weightError,
                                onPickWeight = onPickWeight,
                                onNutrientsClick = { if (!selecting && !slider.animating) onGoals(date) },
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
                        page == null -> item { DayLoading(date) }
                        page.loadFailed -> item { ErrorWithRetry(R.string.diary_read_error, onRetry) }
                        else -> dayContent(
                            page, compactCards, showLabels, onAdd, onEdit, onRequestDelete,
                            onFoodStatistics = onFoodStatistics,
                            selectedIds = if (date == state.date) selectedIds else emptySet(),
                            onSelect = { id ->
                                if (!slider.animating && date == state.date) {
                                    selection = if (id in selection) selection - id else selection + id
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showPicker) {
        DateDialog(
            current = state.date,
            today = state.today,
            calendarMarks = calendarMarks,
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
    Scaffold(
        containerColor = containerColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                modifier = if (hazeState != null) {
                    Modifier.pinnedHeaderGlass(hazeState) { blurIntensity }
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

// Откладывается только надпись. Готовая страница и ошибка показываются сразу.
@Composable
private fun DayLoading(date: String) {
    var visible by remember(date) { mutableStateOf(false) }
    LaunchedEffect(date) {
        delay(DiaryLoadingDelayMillis.toLong())
        visible = true
    }
    if (visible) CenteredMessage(stringResource(R.string.loading))
}

private fun androidx.compose.foundation.lazy.LazyListScope.dayContent(
    state: DayPage,
    compactCards: Boolean,
    showLabels: Boolean,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: (DiaryEntry) -> Unit,
    onFoodStatistics: (FoodKind, String) -> Unit,
    selectedIds: Set<String>,
    onSelect: (String) -> Unit,
) {
    item {
        PrimaryButton(
            stringResource(R.string.diary_add_food),
            onAdd,
            enabled = selectedIds.isEmpty(),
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
                manual = entry.manual != null,
                grams = entry.portionGrams,
                nutrients = Nutrition.entry(entry),
                compact = compactCards,
                labels = if (showLabels) entry.labels else emptySet(),
                isSelected = entry.id in selectedIds,
                onSelect = { onSelect(entry.id) },
                onEdit = {
                    if (selectedIds.isEmpty()) onEdit(entry.id)
                    else onSelect(entry.id)
                },
                onStatistics = entry.foodKind?.takeIf { entry.manual == null }?.let { kind ->
                    { onFoodStatistics(kind, entry.foodId) }
                },
                onDelete = if (selectedIds.isEmpty()) ({ onRequestDelete(entry) }) else null,
            )
        }
    }
}

/**
 * Итоги дня и вес тела одним рядом.
 * [onNutrientsClick] — одна область на четырёх плашках КБЖУ.
 */
@Composable
private fun DayTotalsRow(
    selectionCount: Int?,
    statuses: Map<NutrientMetric, GoalStatus>?,
    goals: Map<NutrientMetric, GoalCondition>,
    animateTotals: Boolean,
    nutrients: Nutrients,
    weightKg: Double?,
    weightErrorRes: Int?,
    onPickWeight: (Double) -> Unit,
    onNutrientsClick: (() -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = PinnedSummaryGap)) {
        DaySummary(
            nutrients, weightKg, selectionCount = selectionCount,
            onWeightClick = if (selectionCount == null) ({ open = true }) else null,
            onNutrientsClick = onNutrientsClick.takeIf { selectionCount == null },
            goals = goals,
            statuses = statuses,
            displayed = displayedTotals(nutrients, animateTotals, selectionCount != null),
        )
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

// DayPages задаёт ключ даты. Новая композиция сразу получает точный итог.
@Composable
internal fun displayedTotals(target: Nutrients, enabled: Boolean, selecting: Boolean): Nutrients {
    var visible by remember { mutableStateOf(target) }
    // При снятии последней отметки плавно возвращаемся к итогу дня.
    var selectionMotion by remember { mutableStateOf(false) }
    val animateChange = enabled || selecting || selectionMotion
    LaunchedEffect(target, enabled, selecting) {
        if (selecting) selectionMotion = true
        if (animateChange && visible != target) {
            val start = visible
            animate(0f, 1f, animationSpec = tween(StandardMotionMillis)) { fraction, _ ->
                visible = interpolateTotals(start, target, fraction)
            }
        }
        visible = target
        selectionMotion = selecting
    }
    return if (animateChange) visible else target
}

internal fun interpolateTotals(start: Nutrients, end: Nutrients, fraction: Float): Nutrients {
    if (fraction >= 1f) return end
    fun between(a: Double, b: Double) = a + (b - a) * fraction
    return Nutrients(
        between(start.kcal, end.kcal), between(start.protein, end.protein),
        between(start.fat, end.fat), between(start.carbs, end.carbs),
    )
}

@Composable
internal fun DaySummary(
    nutrients: Nutrients,
    weightKg: Double?,
    onWeightClick: (() -> Unit)? = null,
    onNutrientsClick: (() -> Unit)? = null,
    displayed: Nutrients = nutrients,
    goals: Map<NutrientMetric, GoalCondition> = emptyMap(),
    statuses: Map<NutrientMetric, GoalStatus>? = null,
    selectionCount: Int? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - SummaryGap * 4) / 5
        val chip = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = SummaryChipAlpha)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SummaryGap)) {
            val totals = Modifier.weight(1f)
            NutrientTotals(
                nutrients,
                if (onNutrientsClick == null) totals else
                    totals.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClickLabel = stringResource(R.string.goals), onClick = onNutrientsClick),
                containerColor = chip,
                displayed = displayed,
                goals = goals,
                statuses = statuses,
            )
            val shape = MaterialTheme.shapes.small
            val colors = CardDefaults.cardColors(containerColor = chip)
            val cell = Modifier.width(cellWidth).heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
            SelectionHeader(selectionCount) { count ->
                val mass: @Composable () -> Unit = {
                    SummaryCellText(
                        if (count == null) R.string.diary_body_mass else R.string.repeat_count,
                        count?.toString() ?: weightKg?.let(Format::inputNumber) ?: stringResource(R.string.value_unavailable),
                        if (count == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                    )
                }
                if (onWeightClick == null || count != null) {
                    Card(modifier = cell, shape = shape, colors = colors) { mass() }
                } else {
                    Card(onClick = onWeightClick, modifier = cell, shape = shape, colors = colors) { mass() }
                }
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

/** Между шапкой, итогами, карточками и остальными элементами списка. */
private val DiaryItemGap = AppSpacing.cards

/** Неподвижная половина зазора между итогами и кнопкой. */
private val PinnedSummaryGap = AppSpacing.pinnedHeaderGap

/** Зазор между пятью плашками итогов и веса. */
private val SummaryGap = AppSpacing.group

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

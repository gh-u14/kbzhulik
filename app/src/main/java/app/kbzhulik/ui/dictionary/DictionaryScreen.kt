package app.kbzhulik.ui.dictionary

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.DictionaryFilter
import app.kbzhulik.domain.DictionaryResults
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.FoodLabelFilter
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.LabelMode
import app.kbzhulik.domain.labels
import app.kbzhulik.ui.ShortMotionMillis
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.LabelIcon
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SearchCapsule
import app.kbzhulik.ui.common.foodDisplayName
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.common.title
import app.kbzhulik.ui.food.FoodListState
import app.kbzhulik.ui.food.FoodListViewModel
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.theme.foodIconTint
import app.kbzhulik.ui.topLevelContentPadding
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun DictionaryScreen(
    viewModel: FoodListViewModel,
    onNew: (FoodKind) -> Unit,
    onOpen: (FoodSummary) -> Unit,
    onCopy: (FoodSummary) -> Unit,
    onOpenArchive: () -> Unit,
    onStatistics: (FoodSummary) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showLabels by LocalContext.current.appContainer.themePreferences.showFoodLabels.collectAsStateWithLifecycle()
    // Обновляем уже при появлении под уходящей формой, сохраняя прежние данные до ответа.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.reload() }

    DictionaryContent(
        state, showLabels, viewModel::selectType, viewModel::selectClasses, viewModel::reload,
        onNew, onOpen, onCopy, onOpenArchive, onStatistics,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DictionaryContent(
    state: FoodListState,
    showLabels: Boolean,
    onType: (DictionaryFilter) -> Unit,
    onClasses: (FoodLabelFilter) -> Unit,
    onRetry: () -> Unit,
    onNew: (FoodKind) -> Unit,
    onOpen: (FoodSummary) -> Unit,
    onCopy: (FoodSummary) -> Unit,
    onOpenArchive: () -> Unit,
    onStatistics: (FoodSummary) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filter = state.type
    val classes = state.classes
    val foods = state.foods
    val results = remember(foods, query, classes) { foods?.let { FoodSearch.dictionary(it, query, classes) } }
    val visible = results?.get(filter).orEmpty()

    val list = rememberLazyListState()
    // Одинаковый отступ в обеих шапках сохраняет ход анимации. Список и Haze занимают весь экран.
    val systemTop = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val pinnedHeight = with(LocalDensity.current) { TouchHeight.roundToPx() + systemTop.roundToPx() }
    val progress = remember(list, pinnedHeight) {
        derivedStateOf { list.headerProgress(pinnedHeight) }
    }
    val haze = rememberHazeState()
    val blurDistance = with(LocalDensity.current) { 32.dp.roundToPx() }
    val hasCards = visible.isNotEmpty()
    val blur by remember(list, hasCards, pinnedHeight, blurDistance) {
        derivedStateOf {
            val first = list.layoutInfo.visibleItemsInfo.firstOrNull()
            if (first == null) 0f else dictionaryBlurIntensity(
                hasCards, first.index, first.size + first.offset - pinnedHeight, blurDistance,
            )
        }
    }
    val searchInteractions = remember { MutableInteractionSource() }
    val focused by searchInteractions.collectIsFocusedAsState()
    val editing = focused && WindowInsets.isImeVisible
    LaunchedEffect(list, pinnedHeight, editing) {
        if (editing) return@LaunchedEffect
        snapshotFlow { list.isScrollInProgress }.collect { scrolling ->
            if (scrolling) return@collect
            val first = list.layoutInfo.visibleItemsInfo.firstOrNull() ?: return@collect
            if (first.index != 0) return@collect
            val delta = dictionarySnapDelta(-first.offset, first.size - pinnedHeight)
            // Новый жест отменяет только доводку, наблюдение за списком остаётся.
            if (delta != 0 && (delta < 0 || list.canScrollForward)) {
                launch { list.animateScrollBy(delta.toFloat(), tween(ShortMotionMillis)) }
            }
        }
    }
    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val counts = if (state.failed) null else results
    val updateQuery: (String) -> Unit = { query = it }

    val bottom = topLevelContentPadding().calculateBottomPadding()
    val density = LocalDensity.current
    // Если все карточки помещаются только под компактной шапкой, оставляем место для конца жеста.
    val spare by remember(list, bottom, density, pinnedHeight) {
        derivedStateOf {
            val info = list.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val last = info.visibleItemsInfo.lastOrNull()
            if (first?.index != 0 || last == null || last.index != info.totalItemsCount - 1) 0.dp
            else with(density) {
                val overflow = last.offset + last.size - first.offset + bottom.roundToPx() - info.viewportSize.height
                if (overflow > 0) (first.size - pinnedHeight - overflow).coerceAtLeast(0).toDp() else 0.dp
            }
        }
    }

    val showCapsules by remember(progress) { derivedStateOf { progress.value >= IconArrival } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().hazeSource(haze),
            state = list,
            contentPadding = PaddingValues(
                start = AppSpacing.screen,
                end = AppSpacing.screen,
                bottom = bottom + spare,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
        ) {
            item(key = "dictionaryHeader") {
                MorphingHeader(Modifier.padding(top = systemTop), { progress.value }, showCapsules) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.dictionary_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        IconButton(onClick = onOpenArchive, modifier = Modifier.size(48.dp)) {
                            Icon(AppIcons.Archive, contentDescription = stringResource(R.string.archive_screen))
                        }
                    }
                    PrimaryButton(stringResource(R.string.new_product), { onNew(FoodKind.Product) }, compact = true)
                    PrimaryButton(stringResource(R.string.new_recipe), { onNew(FoodKind.Recipe) }, compact = true)
                    Box { SearchCapsule(stringResource(R.string.dictionary_search), query, updateQuery, searchFocus, searchInteractions) }
                }
            }
            when {
                foods == null && state.failed -> item { ErrorWithRetry(R.string.dictionary_read_error, onRetry) }
                foods == null -> item { CenteredMessage(stringResource(R.string.loading)) }
                visible.isEmpty() -> item {
                    val empty = foods.none { !it.archived }
                    CenteredMessage(
                        stringResource(if (empty) R.string.dictionary_empty else R.string.dictionary_nothing_found),
                        icon = if (empty) AppIcons.BookOpen else AppIcons.SearchX,
                    )
                }
                else -> items(visible, key = { "${it.kind.json}:${it.id}" }) { food ->
                    var expanded by remember { mutableStateOf(false) }
                    val copyLabel = stringResource(R.string.dictionary_copy)
                    Box {
                        FoodCard(
                            food, foodDisplayName(food), onOpen, if (showLabels) food.labels else emptySet(),
                            onLongClick = { expanded = true },
                            onLongClickLabel = stringResource(R.string.food_actions),
                        )
                        FoodMenu(copyLabel, expanded, onDismiss = { expanded = false }, onStatistics = {
                            expanded = false
                            onStatistics(food)
                        }) {
                            expanded = false
                            onCopy(food)
                        }
                    }
                }
            }
        }
        if (showCapsules) {
            CompactDictionaryHeader(
                modifier = Modifier.pinnedHeaderGlass(haze) { blur }.padding(top = systemTop),
                backgroundAlpha = { capsuleAlpha(progress.value) },
                onNew = onNew,
                onSearch = {
                    // Капсулы исчезнут во время прокрутки, поэтому корутина принадлежит экрану.
                    scope.launch {
                        list.animateScrollToItem(0)
                        searchFocus.requestFocus()
                        keyboard?.show()
                    }
                },
            )
        }
        // Общий якорь меню остаётся в композиции, даже если фильтрация развернула шапку.
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = systemTop, end = AppSpacing.screen)
                .offset {
                    val distance = (list.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0) - pinnedHeight
                    val travel = (progress.value / IconArrival).coerceAtMost(1f)
                    IntOffset(0, (distance.coerceAtLeast(0) * (1f - travel)).roundToInt())
                },
        ) {
            DictionaryFilterMenu(filter, classes, counts, onType, onClasses)
        }
    }
}

// Сам элемент остаётся в списке и после смены шапки, поэтому смещения карточек постоянны.
private fun LazyListState.headerProgress(pinnedHeight: Int): Float {
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    return dictionaryHeaderProgress(first.index, first.offset, first.size, pinnedHeight)
}

internal fun dictionaryHeaderProgress(firstIndex: Int, offset: Int, height: Int, pinnedHeight: Int): Float {
    if (firstIndex > 0) return 1f
    val distance = (height - pinnedHeight).coerceAtLeast(1)
    return ((-offset).toFloat() / distance).coerceIn(0f, 1f)
}

internal fun dictionarySnapDelta(offset: Int, distance: Int): Int = when {
    offset <= 0 || offset >= distance -> 0
    offset * 2 < distance -> -offset
    else -> distance - offset
}

private const val IconArrival = 0.8f

// Размытие усиливается, когда за кнопками действительно проходят карточки.
internal fun dictionaryBlurIntensity(hasCards: Boolean, index: Int, remaining: Int, distance: Int): Float {
    if (!hasCards) return 0f
    if (index > 0) return 1f
    if (remaining >= 0) return 0f
    return (-remaining.toFloat() / distance.coerceAtLeast(1)).coerceAtMost(1f)
}

private fun capsuleAlpha(progress: Float) =
    ((progress - IconArrival) / (1f - IconArrival)).coerceIn(0f, 1f)

// Раскладка всегда занимает развёрнутую высоту. До закрепления иконки декоративные,
// у них нет обработчиков нажатия и второй копии подписи для TalkBack.
@Composable
private fun MorphingHeader(
    modifier: Modifier,
    progress: () -> Float,
    pinned: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Layout(
        content = {
            content()
            NewFoodIcon(FoodKind.Product, null)
            NewFoodIcon(FoodKind.Recipe, null)
            Icon(AppIcons.Search, null, tint = colors.onSurface)
        },
        modifier = if (pinned) modifier.clearAndSetSemantics {} else modifier,
    ) { children, constraints ->
        val width = constraints.maxWidth
        val full = constraints.copy(minWidth = width)
        val half = (width - AppSpacing.group.roundToPx()) / 2
        val button = constraints.copy(minWidth = half, maxWidth = half)
        val title = children[0].measure(full)
        val product = children[1].measure(button)
        val recipe = children[2].measure(button)
        val touch = TouchHeight.roundToPx()
        val searchWidth = (width - touch - AppSpacing.related.roundToPx()).coerceAtLeast(0)
        val search = children[3].measure(Constraints.fixedWidth(searchWidth))
        val icons = children.drop(4).map { it.measure(Constraints()) }
        val top = AppSpacing.screen.roundToPx()
        val gap = AppSpacing.related.roundToPx()
        val actionsY = top + title.height + AppSpacing.cards.roundToPx()
        val searchY = actionsY + maxOf(product.height, recipe.height) + gap
        val height = searchY + maxOf(search.height, touch)
        layout(width, height) {
            if (pinned) return@layout
            val p = progress()
            val scroll = (height - touch) * p
            val travel = (p / IconArrival).coerceAtMost(1f)
            val iconAlpha = ((travel - 0.2f) / 0.45f).coerceIn(0f, 1f)
            if (p < 0.5f) {
                // Заголовок гаснет до пересечения со значками строки состояния.
                val titleY = (scroll + top * (1f - 2f * p)).roundToInt()
                title.placeRelativeWithLayer(0, titleY) { alpha = 1f - 2f * p }
            }

            // Центр каждого элемента движется к своей кнопке. Равномерный масштаб
            // сохраняет пропорции текста и зазор между сходящимися строками.
            fun Placeable.move(x: Int, y: Int, targetX: Int, icon: Placeable) {
                val cx = (x + this.width / 2f) * (1 - travel) + (targetX + touch / 2f) * travel
                val cy = (y + this.height / 2f) * (1 - travel) + touch / 2f * travel + scroll
                fun Placeable.center(scale: Float, opacity: Float) {
                    val left = (cx - this.width / 2f).roundToInt()
                    val topEdge = (cy - this.height / 2f).roundToInt()
                    placeRelativeWithLayer(left, topEdge) {
                        scaleX = scale
                        scaleY = scale
                        alpha = opacity
                    }
                }
                if (iconAlpha < 1f) center(1f - travel, 1f - iconAlpha)
                if (iconAlpha > 0f) icon.center(0.65f + 0.35f * travel, iconAlpha)
            }
            product.move(0, actionsY, 0, icons[0])
            recipe.move(width - half, actionsY, touch, icons[1])
            search.move(0, searchY, width - 2 * touch, icons[2])
        }
    }
}

@Composable
private fun CompactDictionaryHeader(
    modifier: Modifier,
    backgroundAlpha: () -> Float,
    onNew: (FoodKind) -> Unit,
    onSearch: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val capsule = Modifier.clip(CapsuleShape).drawBehind {
        drawRect(colors.surfaceContainerHigh, alpha = backgroundAlpha())
    }
    // Surface не пропускает касания между капсулами к скрытым строкам.
    Surface(modifier = modifier, color = Color.Transparent, contentColor = colors.onSurface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screen).padding(bottom = AppSpacing.pinnedHeaderGap),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(capsule) {
                NewFoodButton(FoodKind.Product, stringResource(R.string.new_product), onNew)
                NewFoodButton(FoodKind.Recipe, stringResource(R.string.new_recipe), onNew)
            }
            Row(capsule) {
                IconButton(onClick = onSearch, modifier = Modifier.size(TouchHeight)) {
                    Icon(AppIcons.Search, stringResource(R.string.search_label))
                }
                Spacer(Modifier.size(TouchHeight))
            }
        }
    }
}

@Composable
private fun FoodMenu(label: String, expanded: Boolean, onDismiss: () -> Unit, onStatistics: () -> Unit, onCopy: () -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, (-4).dp),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        listOf(
            Triple(label, AppIcons.Copy, onCopy),
            Triple(stringResource(R.string.diary_statistics), AppIcons.ChartColumn, onStatistics),
        ).forEach { (text, icon, action) ->
            Button(
                onClick = action,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp).heightIn(min = CapsuleButtonHeight),
                shape = CapsuleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(AppIcons.Small))
                Spacer(Modifier.size(8.dp))
                Text(text, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DictionaryFilterMenu(
    filter: DictionaryFilter,
    classes: FoodLabelFilter,
    results: DictionaryResults?,
    onSelect: (DictionaryFilter) -> Unit,
    onClasses: (FoodLabelFilter) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val filtered = filter != DictionaryFilter.All || classes.active
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(TouchHeight).semantics { selected = filtered }) {
            Icon(
                AppIcons.ListFilter,
                stringResource(R.string.dictionary_filter),
                tint = if (filtered) colors.primary else colors.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DictionaryFilter.entries.forEach { option ->
                val active = option == filter
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = active },
                    text = { Text(filterLabel(option)) },
                    leadingIcon = { RadioButton(selected = active, onClick = null) },
                    trailingIcon = { results?.let { Text(it[option].size.toString()) } },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
            HorizontalDivider()
            (FoodLabel.entries + null).forEach { label ->
                val mode = classes[label]
                val included = mode == LabelMode.Include
                val description = stringResource(
                    when (mode) {
                        LabelMode.Ignore -> R.string.filter_ignore
                        LabelMode.Include -> R.string.filter_include
                        LabelMode.Exclude -> R.string.filter_exclude
                    },
                )
                DropdownMenuItem(
                    modifier = Modifier.background(if (included) colors.primaryContainer else Color.Transparent)
                        .semantics { stateDescription = description },
                    text = {
                        Text(
                            stringResource(label?.title() ?: R.string.filter_no_class),
                            color = if (included) colors.onPrimaryContainer else colors.onSurface,
                            textDecoration = if (mode == LabelMode.Exclude) TextDecoration.LineThrough else null,
                        )
                    },
                    leadingIcon = { if (label != null) LabelIcon(label) },
                    trailingIcon = {
                        when (mode) {
                            LabelMode.Include -> Icon(AppIcons.Plus, null, tint = colors.onPrimaryContainer)
                            LabelMode.Exclude -> Icon(AppIcons.X, null)
                            LabelMode.Ignore -> Unit
                        }
                    },
                    onClick = { onClasses(classes.cycle(label)) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filter_reset_classes)) },
                enabled = classes.active,
                onClick = { onClasses(FoodLabelFilter()) },
            )
        }
    }
}

@Composable
private fun NewFoodButton(kind: FoodKind, label: String, onNew: (FoodKind) -> Unit) {
    IconButton(onClick = { onNew(kind) }, modifier = Modifier.size(TouchHeight)) {
        NewFoodIcon(kind, label)
    }
}

@Composable
private fun NewFoodIcon(kind: FoodKind, label: String?) {
    Box(Modifier.size(32.dp)) {
        Icon(AppIcons.forFood(kind), label, Modifier.align(Alignment.CenterStart), tint = foodIconTint(kind))
        Icon(
            AppIcons.Plus, contentDescription = null,
            modifier = Modifier.align(Alignment.TopEnd).size(AppIcons.Small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CapsuleShape),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

private val TouchHeight = 48.dp

@Composable
private fun filterLabel(filter: DictionaryFilter): String = stringResource(
    when (filter) {
        DictionaryFilter.All -> R.string.filter_all
        DictionaryFilter.Products -> R.string.filter_products
        DictionaryFilter.Recipes -> R.string.filter_recipes
    },
)

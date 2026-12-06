package app.kbzhulik.ui.dictionary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DictionaryFilter
import app.kbzhulik.domain.DictionaryResults
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CapsuleButtonHeight
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.foodDisplayName
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.food.FoodListViewModel
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.theme.foodIconTint
import app.kbzhulik.ui.topLevelContentPadding
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryScreen(
    viewModel: FoodListViewModel,
    onNew: (FoodKind) -> Unit,
    onOpen: (FoodSummary) -> Unit,
    onOpenArchive: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(DictionaryFilter.All.name) }
    val filter = DictionaryFilter.valueOf(filterName)
    // Обновляем уже при появлении под уходящей формой, сохраняя прежние данные до ответа.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.reload() }

    val foods = state.foods
    val results = remember(foods, query) { foods?.let { FoodSearch.dictionary(it, query) } }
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
                launch { list.animateScrollBy(delta.toFloat(), tween(220)) }
            }
        }
    }
    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val counts = if (state.failed) null else results
    val updateQuery: (String) -> Unit = { query = it }
    val selectFilter: (DictionaryFilter) -> Unit = { filterName = it.name }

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
                MorphingHeader(Modifier.padding(top = systemTop), { progress.value }, showCapsules, filter) {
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
                    Box { DictionarySearch(query, updateQuery, searchFocus, searchInteractions) }
                    DictionaryFilters(filter, counts, selectFilter)
                }
            }
            when {
                foods == null && state.failed -> item { ErrorWithRetry(R.string.dictionary_read_error, viewModel::reload) }
                foods == null -> item { CenteredMessage(stringResource(R.string.loading)) }
                visible.isEmpty() -> item {
                    val empty = foods.none { !it.archived }
                    CenteredMessage(
                        stringResource(if (empty) R.string.dictionary_empty else R.string.dictionary_nothing_found),
                        icon = if (empty) AppIcons.BookOpen else AppIcons.SearchX,
                    )
                }
                else -> items(visible, key = { "${it.kind.json}:${it.id}" }) { food -> FoodCard(food, foodDisplayName(food), onOpen) }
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
                filter = filter,
                results = counts,
                onSelect = selectFilter,
            )
        }
    }
}

// Высота первого элемента учитывает переносы текста и вертикальную раскладку фильтров.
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
    filter: DictionaryFilter,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Layout(
        content = {
            content()
            NewFoodIcon(FoodKind.Product, null)
            NewFoodIcon(FoodKind.Recipe, null)
            Icon(AppIcons.Search, null, tint = colors.onSurface)
            Icon(AppIcons.ListFilter, null, tint = if (filter == DictionaryFilter.All) colors.onSurfaceVariant else colors.primary)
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
        val search = children[3].measure(full)
        val filters = children[4].measure(full)
        val icons = children.drop(5).map { it.measure(Constraints()) }
        val touch = TouchHeight.roundToPx()
        val top = AppSpacing.screen.roundToPx()
        val gap = AppSpacing.related.roundToPx()
        val actionsY = top + title.height + AppSpacing.cards.roundToPx()
        val searchY = actionsY + maxOf(product.height, recipe.height) + gap
        val filtersY = searchY + search.height + gap
        val height = filtersY + filters.height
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
            filters.move(0, filtersY, width - touch, icons[3])
        }
    }
}

@Composable
private fun CompactDictionaryHeader(
    modifier: Modifier,
    backgroundAlpha: () -> Float,
    onNew: (FoodKind) -> Unit,
    onSearch: () -> Unit,
    filter: DictionaryFilter,
    results: DictionaryResults?,
    onSelect: (DictionaryFilter) -> Unit,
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
                DictionaryFilterMenu(filter, results, onSelect)
            }
        }
    }
}

@Composable
private fun DictionaryFilterMenu(
    filter: DictionaryFilter,
    results: DictionaryResults?,
    onSelect: (DictionaryFilter) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(TouchHeight)) {
            Icon(
                AppIcons.ListFilter,
                stringResource(R.string.dictionary_filter),
                tint = if (filter == DictionaryFilter.All) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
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
private val CapsuleInset = (TouchHeight - CapsuleButtonHeight) / 2

@Composable
private fun DictionarySearch(
    query: String,
    onQueryChange: (String) -> Unit,
    focus: FocusRequester,
    interactions: MutableInteractionSource,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    val label = stringResource(R.string.dictionary_search)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
        singleLine = true,
        interactionSource = interactions,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    ) { input ->
        Box {
            Box(
                Modifier.matchParentSize().padding(vertical = CapsuleInset)
                    .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, CapsuleShape),
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = TouchHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(TouchHeight), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant)
                }
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (query.isEmpty()) {
                        Text(label, Modifier.clearAndSetSemantics {}, style = style, color = colors.onSurfaceVariant)
                    }
                    input()
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        modifier = Modifier.size(TouchHeight),
                        onClick = {
                            onQueryChange("")
                            focus.requestFocus()
                            keyboard?.show()
                        },
                    ) {
                        Icon(AppIcons.X, contentDescription = stringResource(R.string.clear_search))
                    }
                }
            }
        }
    }
}

@Composable
private fun filterLabel(filter: DictionaryFilter): String = stringResource(
    when (filter) {
        DictionaryFilter.All -> R.string.filter_all
        DictionaryFilter.Products -> R.string.filter_products
        DictionaryFilter.Recipes -> R.string.filter_recipes
    },
)

@Composable
private fun DictionaryFilters(
    selected: DictionaryFilter,
    results: DictionaryResults?,
    onSelect: (DictionaryFilter) -> Unit,
) {
    val filters = DictionaryFilter.entries
    val labels = filters.map { filterLabel(it) }
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelLarge
    val countStyle = MaterialTheme.typography.labelSmall.toSpanStyle()
    val counted = results?.let {
        filters.map { filter ->
            buildAnnotatedString {
                append(labels[filter.ordinal])
                withStyle(countStyle) {
                    append('\u00A0')
                    append(results[filter].size.toString())
                }
            }
        }
    }
    val measurer = rememberTextMeasurer()
    val position by animateFloatAsState(selected.ordinal.toFloat(), tween(220), label = "dictionaryFilter")
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val widest = labels.maxOf { measurer.measure(it, style).size.width }
        val segment = constraints.maxWidth / filters.size
        val vertical = segment < widest + with(LocalDensity.current) { 16.dp.roundToPx() }
        val available = (if (vertical) constraints.maxWidth else segment) - with(LocalDensity.current) { 8.dp.roundToPx() }
        val fitting = counted?.takeIf { options ->
            options.all { measurer.measure(it, style).size.width <= available }
        }
        val track = Modifier.fillMaxWidth().drawBehind {
            val width = if (vertical) size.width else size.width / filters.size
            val inset = CapsuleInset.toPx()
            val step = if (vertical) size.height / filters.size else size.height
            val height = step - 2 * inset
            val radius = CornerRadius(height / 2)
            drawRoundRect(colors.surfaceContainerHigh, Offset(0f, inset), Size(size.width, size.height - 2 * inset), radius)
            val index = if (layoutDirection == LayoutDirection.Rtl) filters.lastIndex - position else position
            val origin = if (vertical) Offset(0f, inset + position * step) else Offset(index * width, inset)
            val edge = 1.dp.toPx()
            drawRoundRect(colors.primary, origin, Size(width, height), radius)
            drawRoundRect(
                colors.primaryContainer,
                origin + Offset(edge, edge),
                Size(width - 2 * edge, height - 2 * edge),
                CornerRadius(height / 2 - edge),
            )
        }
        val option: @Composable (DictionaryFilter, Modifier) -> Unit = { filter, modifier ->
            val interactions = remember { MutableInteractionSource() }
            Box(
                modifier.heightIn(min = TouchHeight)
                    .selectable(
                        selected = selected == filter,
                        interactionSource = interactions,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(filter) },
                    )
                    // Только подсветка ограничена капсулой, касание остаётся на всей высоте строки.
                    .padding(vertical = CapsuleInset)
                    .clip(CapsuleShape)
                    .indication(interactions, LocalIndication.current)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    fitting?.get(filter.ordinal) ?: AnnotatedString(labels[filter.ordinal]),
                    style = style,
                    color = if (filter == selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
        if (vertical) {
            Column(track) { filters.forEach { option(it, Modifier.fillMaxWidth()) } }
        } else {
            Row(track) { filters.forEach { option(it, Modifier.weight(1f)) } }
        }
    }
}

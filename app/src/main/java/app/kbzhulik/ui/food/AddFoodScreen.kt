package app.kbzhulik.ui.food

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.labels
import app.kbzhulik.ui.ShortMotionMillis
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.SearchCapsule
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.diary.diaryHeaderBlurIntensity
import app.kbzhulik.ui.theme.AppSpacing
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun AddFoodScreen(
    viewModel: FoodListViewModel,
    onManual: () -> Unit,
    date: String,
    onBack: () -> Unit,
    onSelect: (FoodSummary) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showLabels by LocalContext.current.appContainer.themePreferences.showFoodLabels.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.reload() }
    AddFoodContent(state, date, showLabels, onBack, onSelect, viewModel::reload, onManual)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddFoodContent(
    state: FoodListState,
    date: String,
    showLabels: Boolean,
    onBack: () -> Unit,
    onSelect: (FoodSummary) -> Unit,
    onRetry: () -> Unit,
    onManual: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    val recent = query.isBlank()
    val foods = state.foods
    val rows = remember(foods, query) {
        when {
            foods == null -> emptyList()
            recent -> FoodSearch.recent(foods)
            else -> FoodSearch.filter(foods, query)
        }
    }
    val list = rememberLazyListState()
    val haze = rememberHazeState()
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    var barHeight by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val compact by remember(list) { derivedStateOf { list.actionProgress() >= Arrival } }
    LaunchedEffect(compact) {
        if (compact) manager.clearFocus()
    }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling ->
            if (scrolling || list.firstVisibleItemIndex != 0) return@collect
            val distance = list.collapseDistance()
            val offset = list.firstVisibleItemScrollOffset
            if (offset in 1 until distance) {
                val target = if (offset * 2 >= distance) distance else 0
                launch { list.animateScrollBy((target - offset).toFloat(), tween(ShortMotionMillis)) }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().hazeSource(haze),
            state = list,
            contentPadding = PaddingValues(
                start = AppSpacing.screen,
                end = AppSpacing.screen,
                top = with(density) { headerHeight.toDp() },
                bottom = AppSpacing.group,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
        ) {
            item(key = "addActions") {
                FoodActions(list, compact, headerHeight - barHeight) {
                    Box {
                        SearchCapsule(stringResource(R.string.search_label), query, {
                            query = it
                            list.requestScrollToItem(0)
                        }, focus)
                    }
                    SecondaryButton(stringResource(R.string.manual_action), onManual, Modifier.fillMaxWidth())
                }
            }
            when {
                foods == null -> item {
                    if (state.failed) ErrorWithRetry(R.string.dictionary_read_error, onRetry)
                    else CenteredMessage(stringResource(R.string.loading))
                }
                rows.isEmpty() -> item {
                    CenteredMessage(
                        stringResource(if (recent) R.string.search_no_recent else R.string.add_no_matches),
                        icon = if (recent) AppIcons.History else AppIcons.SearchX,
                    )
                }
                else -> {
                    item {
                        Text(
                            stringResource(if (recent) R.string.search_recent else R.string.search_results),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    items(rows, key = { "${it.kind}:${it.id}" }) { food ->
                        FoodCard(food, food.name, onSelect, if (showLabels) food.labels else emptySet())
                    }
                }
            }
        }
        Column(
            // Касания свободной части шапки не должны выбирать карточку под ней.
            Modifier.onSizeChanged { headerHeight = it.height }.pointerInput(Unit) {}.pinnedHeaderGlass(haze) {
                diaryHeaderBlurIntensity(
                    rows.isNotEmpty(), list.firstVisibleItemIndex, (list.firstVisibleItemScrollOffset - list.actionHeight()).coerceAtLeast(0) / density.density,
                )
            },
        ) {
            TopAppBar(
                modifier = Modifier.onSizeChanged { barHeight = it.height },
                title = { Text(stringResource(R.string.add_title), Modifier.semantics { heading() }, maxLines = 1) },
                actions = {
                    if (compact) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    list.animateScrollToItem(0)
                                    focus.requestFocus()
                                    keyboard?.show()
                                }
                            },
                            modifier = Modifier.size(48.dp),
                        ) { Icon(AppIcons.Search, stringResource(R.string.search_label)) }
                        IconButton(onClick = onManual, modifier = Modifier.size(48.dp)) {
                            Icon(AppIcons.Hand, stringResource(R.string.manual_action))
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
            Text(
                stringResource(R.string.date_line, DateKeys.formatLong(date)),
                Modifier.padding(horizontal = AppSpacing.screen).padding(bottom = AppSpacing.cards),
            )
        }
    }
}

private const val Arrival = 0.8f

private fun LazyListState.actionHeight(): Int =
    layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.size ?: 0

// У короткой выдачи до нижнего края может оставаться меньше высоты обеих кнопок.
private fun LazyListState.collapseDistance(): Int {
    val info = layoutInfo
    val height = actionHeight()
    val last = info.visibleItemsInfo.lastOrNull() ?: return height
    if (last.index != info.totalItemsCount - 1) return height
    val remaining = last.offset + last.size + info.afterContentPadding - info.viewportEndOffset
    return (firstVisibleItemScrollOffset + remaining).coerceIn(0, height)
}

private fun LazyListState.actionProgress(): Float =
    if (firstVisibleItemIndex > 0) 1f
    else (firstVisibleItemScrollOffset.toFloat() / collapseDistance().coerceAtLeast(1)).coerceAtMost(1f)

// Высота первой строки постоянна, поэтому движение элементов не сдвигает список.
@Composable
private fun FoodActions(
    list: LazyListState,
    compact: Boolean,
    dateHeight: Int,
    content: @Composable () -> Unit,
) {
    Layout(
        modifier = if (compact) Modifier.clearAndSetSemantics {} else Modifier,
        content = {
            content()
            Icon(AppIcons.Search, null)
            Icon(AppIcons.Hand, null)
        },
    ) { children, constraints ->
        val width = constraints.maxWidth
        val search = children[0].measure(Constraints.fixedWidth(width))
        val manual = children[1].measure(Constraints.fixedWidth(width))
        val searchIcon = children[2].measure(Constraints())
        val hand = children[3].measure(Constraints())
        val manualY = search.height + AppSpacing.cards.roundToPx()
        val height = manualY + manual.height
        val right = width + AppSpacing.screen.toPx() - 4.dp.toPx()
        val targetY = -dateHeight - 32.dp.toPx()
        layout(width, height) {
            if (compact) return@layout
            val travel = (list.actionProgress() / Arrival).coerceAtMost(1f)
            val fade = ((travel - 0.15f) / 0.45f).coerceIn(0f, 1f)
            val scroll = list.firstVisibleItemScrollOffset
            fun Placeable.move(y: Int, targetX: Float, icon: Placeable) {
                val cx = width / 2f + (targetX - width / 2f) * travel * (2f - travel)
                val startY = y + this.height / 2f
                val cy = startY + (targetY - startY) * travel * travel + scroll
                fun Placeable.drawAtCenter(scale: Float, opacity: Float) {
                    placeRelativeWithLayer((cx - this.width / 2f).roundToInt(), (cy - this.height / 2f).roundToInt()) {
                        scaleX = scale
                        scaleY = scale
                        alpha = opacity
                    }
                }
                if (fade < 1f) drawAtCenter(1f - travel, 1f - fade)
                if (fade > 0f) icon.drawAtCenter(0.65f + 0.35f * travel, fade)
            }
            search.move(0, right - 72.dp.toPx(), searchIcon)
            manual.move(manualY, right - 24.dp.toPx(), hand)
        }
    }
}

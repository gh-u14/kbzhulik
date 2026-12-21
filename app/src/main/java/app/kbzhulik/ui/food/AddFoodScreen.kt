package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.appContainer
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.labels
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.SearchCapsule
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.diary.diaryHeaderBlurIntensity
import app.kbzhulik.ui.theme.AppSpacing
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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
            item {
                SecondaryButton(stringResource(R.string.manual_action), onManual, Modifier.fillMaxWidth())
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
                    rows.isNotEmpty(), list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset / density.density,
                )
            },
        ) {
            TopAppBar(
                title = { Text(stringResource(R.string.add_title), Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
            Column(
                Modifier.padding(horizontal = AppSpacing.screen).padding(bottom = AppSpacing.group),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
            ) {
                Text(stringResource(R.string.date_line, DateKeys.formatLong(date)))
                SearchCapsule(stringResource(R.string.search_label), query, {
                    query = it
                    list.requestScrollToItem(0)
                })
            }
        }
    }
}

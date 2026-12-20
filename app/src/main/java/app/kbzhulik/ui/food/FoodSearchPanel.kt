package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SearchField
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.theme.AppSpacing

@Composable
fun FoodPickerScreen(
    viewModel: FoodListViewModel,
    title: String,
    onBack: () -> Unit,
    onSelect: (FoodSummary) -> Unit,
    onCreate: (query: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.reload() }

    FlowScreen(title = title, onBack = onBack) {
        val foods = state.foods
        when {
            foods != null -> FoodSearchPanel(foods, query, { query = it }, onSelect, onCreate)
            state.failed -> ErrorWithRetry(R.string.dictionary_read_error, viewModel::reload)
            else -> CenteredMessage(stringResource(R.string.loading))
        }
    }
}

/**
 * Поиск по словарю. До ввода — до пяти недавних позиций. Если совпадений нет,
 * «Добавить в словарь» становится основным действием и переносит запрос в название.
 */
@Composable
fun FoodSearchPanel(
    foods: List<FoodSummary>,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (FoodSummary) -> Unit,
    onCreate: (query: String) -> Unit,
) {
    val needle = query.trim()
    val results = remember(foods, query) { if (needle.isEmpty()) emptyList() else FoodSearch.filter(foods, query) }
    val recent = remember(foods, query) { if (needle.isEmpty()) FoodSearch.recent(foods, 5) else emptyList() }
    val list = if (needle.isNotEmpty()) results else recent
    val activeCount = foods.count { !it.archived }
    val createIsPrimary = if (needle.isNotEmpty()) results.isEmpty() else activeCount == 0

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
        SearchField(
            label = stringResource(R.string.search_label),
            value = query,
            onValueChange = onQueryChange,
        )
        if (createIsPrimary) {
            PrimaryButton(stringResource(R.string.add_to_dictionary), { onCreate(needle) })
        } else {
            SecondaryButton(stringResource(R.string.add_to_dictionary), { onCreate(needle) }, Modifier.fillMaxWidth())
        }
        if (list.isEmpty()) {
            CenteredMessage(
                stringResource(if (needle.isEmpty()) R.string.search_no_recent else R.string.search_no_matches),
                icon = if (needle.isEmpty()) AppIcons.History else AppIcons.SearchX,
            )
        } else {
            Column(
                Modifier.padding(top = AppSpacing.section - AppSpacing.group),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
            ) {
                Text(
                    stringResource(if (needle.isNotEmpty()) R.string.search_results else R.string.search_recent),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                list.forEach { food -> FoodCard(food, food.name, onSelect) }
            }
        }
    }
}

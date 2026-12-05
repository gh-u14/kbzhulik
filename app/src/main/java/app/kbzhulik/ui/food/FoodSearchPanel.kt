package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.kbzhulik.R
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.SearchField
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.theme.AppSpacing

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
        if (needle.isNotEmpty() && results.isEmpty()) {
            Text(stringResource(R.string.search_no_matches), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (needle.isEmpty() && recent.isEmpty()) {
            Text(stringResource(R.string.search_no_recent), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (list.isNotEmpty()) {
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

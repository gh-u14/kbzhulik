package app.kbzhulik.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Format
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.KindBadge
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
        AppTextField(
            label = stringResource(R.string.search_label),
            value = query,
            onValueChange = onQueryChange,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Search,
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
                list.forEach { food -> FoodRow(food, onSelect) }
            }
        }
    }
}

@Composable
private fun FoodRow(food: FoodSummary, onSelect: (FoodSummary) -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clickable(role = Role.Button) { onSelect(food) }
                .padding(horizontal = AppSpacing.compactHorizontal, vertical = AppSpacing.compactVertical),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindBadge(food.kind)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
                Text(food.name, style = MaterialTheme.typography.titleMedium)
                food.per100?.let {
                    Text(
                        stringResource(R.string.kcal_per_100, Format.kcal(it.kcal)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

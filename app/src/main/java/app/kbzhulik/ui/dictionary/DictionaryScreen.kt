package app.kbzhulik.ui.dictionary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DictionaryFilter
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Format
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.KindBadge
import app.kbzhulik.ui.common.foodDisplayName
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.food.FoodListViewModel
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.topLevelContentPadding

@OptIn(ExperimentalMaterial3Api::class)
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
    val visible = if (foods == null) emptyList() else FoodSearch.dictionary(foods, query, filter)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = topLevelContentPadding(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
    ) {
        item {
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
                TextButton(onClick = onOpenArchive, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.archive_screen))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.group), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton(
                    stringResource(R.string.new_product),
                    { onNew(FoodKind.Product) },
                    Modifier.weight(1f),
                    compact = true,
                )
                PrimaryButton(
                    stringResource(R.string.new_recipe),
                    { onNew(FoodKind.Recipe) },
                    Modifier.weight(1f),
                    compact = true,
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                AppTextField(
                    label = stringResource(R.string.dictionary_search),
                    value = query,
                    onValueChange = { query = it },
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                )
                val filters = listOf(
                    DictionaryFilter.All to R.string.filter_all,
                    DictionaryFilter.Products to R.string.filter_products,
                    DictionaryFilter.Recipes to R.string.filter_recipes,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    filters.forEachIndexed { index, (item, label) ->
                        SegmentedButton(
                            selected = filter == item,
                            onClick = { filterName = item.name },
                            shape = SegmentedButtonDefaults.itemShape(index, filters.size, MaterialTheme.shapes.large),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(label)) }
                    }
                }
            }
        }
        when {
            foods == null && state.failed -> item { ErrorWithRetry(R.string.dictionary_read_error, viewModel::reload) }
            foods == null -> item { CenteredMessage(stringResource(R.string.loading)) }
            visible.isEmpty() -> item {
                val empty = foods.none { !it.archived }
                CenteredMessage(stringResource(if (empty) R.string.dictionary_empty else R.string.dictionary_nothing_found))
            }
            else -> items(visible, key = { "${it.kind.json}:${it.id}" }) { food -> DictionaryRow(food, onOpen) }
        }
    }
}

@Composable
private fun DictionaryRow(food: FoodSummary, onOpen: (FoodSummary) -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clickable(role = Role.Button) { onOpen(food) }
                .padding(horizontal = AppSpacing.compactHorizontal, vertical = AppSpacing.compactVertical),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindBadge(food.kind)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
                Text(foodDisplayName(food), style = MaterialTheme.typography.titleMedium)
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

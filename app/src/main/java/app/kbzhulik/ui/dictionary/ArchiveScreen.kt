package app.kbzhulik.ui.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DictionaryFilter
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.KindBadge
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.foodDisplayName
import app.kbzhulik.ui.theme.AppSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(viewModel: ArchiveViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(DictionaryFilter.All.name) }
    val filter = DictionaryFilter.valueOf(filterName)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.reload() }

    val foods = state.foods
    val visible = if (foods == null) emptyList() else FoodSearch.archived(foods, query, filter)

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(stringResource(R.string.archive_screen), modifier = Modifier.semantics { heading() })
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(AppSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                    AppTextField(
                        label = stringResource(R.string.dictionary_search),
                        value = query,
                        onValueChange = { query = it },
                        imeAction = ImeAction.Search,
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
            state.actionError?.let { error ->
                item { Text(stringResource(error), color = MaterialTheme.colorScheme.error) }
            }
            when {
                foods == null && state.failed -> item { ErrorWithRetry(R.string.dictionary_read_error, viewModel::reload) }
                foods == null -> item { CenteredMessage(stringResource(R.string.loading)) }
                visible.isEmpty() -> item {
                    val empty = foods.none { it.archived }
                    CenteredMessage(stringResource(if (empty) R.string.archive_empty else R.string.dictionary_nothing_found))
                }
                else -> items(visible, key = { "${it.kind.json}:${it.id}" }) { food ->
                    ArchiveRow(
                        food = food,
                        enabled = !state.busy,
                        onRestore = { viewModel.restore(food) },
                        onDelete = { viewModel.requestDelete(food) },
                    )
                }
            }
        }
    }

    state.pendingDelete?.let { food ->
        ConfirmDialog(
            title = stringResource(R.string.archive_delete_title),
            confirmLabel = stringResource(R.string.delete),
            danger = true,
            busy = state.busy,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        ) { Text(stringResource(R.string.archive_delete_message, food.name)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveRow(
    food: FoodSummary,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = AppSpacing.compactHorizontal, vertical = AppSpacing.compactVertical),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.related),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KindBadge(food.kind)
                Text(foodDisplayName(food), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.group), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
                SecondaryButton(stringResource(R.string.archive_restore), onRestore, enabled = enabled)
                TextButton(onClick = onDelete, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

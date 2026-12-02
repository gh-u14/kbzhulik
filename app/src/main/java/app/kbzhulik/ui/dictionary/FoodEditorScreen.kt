package app.kbzhulik.ui.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.DangerButton
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.messageRes
import app.kbzhulik.ui.common.nutrientLine

@Composable
fun FoodEditorScreen(
    viewModel: FoodEditorViewModel,
    onBack: () -> Unit,
    onResult: (FoodEditorResult) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.result) { state.result?.let(onResult) }

    val title = stringResource(
        when {
            state.existingId != null -> if (state.kind == FoodKind.Product) R.string.kind_product else R.string.kind_recipe
            state.kind == FoodKind.Product -> R.string.new_product
            else -> R.string.new_recipe
        },
    )
    FlowScreen(
        title = title,
        onBack = onBack,
        bottomBar = if (state.ready) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.formError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                    PrimaryButton(
                        text = stringResource(if (state.busy) R.string.saving else R.string.save),
                        onClick = viewModel::submit,
                        enabled = !state.busy,
                    )
                }
            }
        } else {
            null
        },
    ) {
        when {
            state.loadFailed -> CenteredMessage(stringResource(R.string.editor_open_failed), isError = true)
            !state.ready -> CenteredMessage(stringResource(R.string.loading))
            else -> EditorForm(state, viewModel)
        }
    }

    if (state.confirmArchive) {
        ConfirmDialog(
            title = stringResource(R.string.archive_title),
            confirmLabel = stringResource(R.string.archive),
            danger = true,
            busy = state.busy,
            onConfirm = viewModel::archive,
            onDismiss = viewModel::cancelArchive,
        ) { Text(stringResource(R.string.archive_message)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorForm(state: FoodEditorUiState, vm: FoodEditorViewModel) {
    fun error(key: String) = state.errors[key]?.messageRes()

    if (state.allowKindSwitch) {
        val kinds = listOf(FoodKind.Product to R.string.kind_product, FoodKind.Recipe to R.string.kind_recipe)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            kinds.forEachIndexed { index, (kind, label) ->
                SegmentedButton(
                    selected = state.kind == kind,
                    onClick = { vm.switchKind(kind) },
                    shape = SegmentedButtonDefaults.itemShape(index, kinds.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(label)) }
            }
        }
    }
    AppTextField(
        label = stringResource(R.string.food_name),
        value = state.name,
        onValueChange = vm::onName,
        errorRes = error(FormKeys.NAME),
    )
    if (state.kind == FoodKind.Product) {
        AppTextField(
            label = stringResource(R.string.kcal_100),
            value = state.kcal,
            onValueChange = vm::onKcal,
            errorRes = error(FormKeys.KCAL),
            hint = stringResource(R.string.kcal_hint),
            keyboardType = KeyboardType.Decimal,
        )
        AppTextField(
            label = stringResource(R.string.protein_100),
            value = state.protein,
            onValueChange = vm::onProtein,
            errorRes = error(FormKeys.PROTEIN),
            keyboardType = KeyboardType.Decimal,
        )
        AppTextField(
            label = stringResource(R.string.fat_100),
            value = state.fat,
            onValueChange = vm::onFat,
            errorRes = error(FormKeys.FAT),
            keyboardType = KeyboardType.Decimal,
        )
        AppTextField(
            label = stringResource(R.string.carbs_100),
            value = state.carbs,
            onValueChange = vm::onCarbs,
            errorRes = error(FormKeys.CARBS),
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
        )
    } else {
        RecipeSection(state, vm, ::error)
    }
    if (state.existingId != null) {
        DangerButton(stringResource(R.string.archive), vm::requestArchive, enabled = !state.busy)
    }
}

@Composable
private fun RecipeSection(state: FoodEditorUiState, vm: FoodEditorViewModel, error: (String) -> Int?) {
    Text(stringResource(R.string.recipe_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.products.all { it.archived }) {
        Text(stringResource(R.string.need_product_first), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    state.rows.forEachIndexed { index, row ->
        IngredientCard(
            row = row,
            products = state.products,
            productError = error(FormKeys.ingredientProduct(index)),
            gramsError = error(FormKeys.ingredientGrams(index)),
            onQuery = { vm.onIngredientQuery(index, it) },
            onPick = { vm.onIngredientPick(index, it) },
            onChange = { vm.onIngredientChange(index) },
            onGrams = { vm.onIngredientGrams(index, it) },
            onRemove = { vm.removeRow(row.key) },
        )
    }
    error(FormKeys.INGREDIENTS)?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    SecondaryButton(stringResource(R.string.ingredient_add), vm::addRow)
    AppTextField(
        label = stringResource(R.string.cooked_weight),
        value = state.cooked,
        onValueChange = vm::onCooked,
        errorRes = error(FormKeys.COOKED_WEIGHT),
        hint = stringResource(R.string.cooked_hint),
        keyboardType = KeyboardType.Decimal,
        imeAction = ImeAction.Done,
    )
    val preview = state.recipePreview
    if (preview != null) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.recipe_total, nutrientLine(preview.total)))
                Text(stringResource(R.string.recipe_per_100, nutrientLine(preview.per100)))
            }
        }
    } else {
        Text(stringResource(R.string.recipe_preview_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun IngredientCard(
    row: IngredientRow,
    products: List<FoodSummary>,
    productError: Int?,
    gramsError: Int?,
    onQuery: (String) -> Unit,
    onPick: (FoodSummary) -> Unit,
    onChange: () -> Unit,
    onGrams: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val selected = products.firstOrNull { it.id == row.productId }
    val needle = row.query.trim().lowercase(RU)
    val matches = if (row.productId.isNotEmpty() || needle.isEmpty()) {
        emptyList()
    } else {
        products.filter { !it.archived && it.name.lowercase(RU).contains(needle) }.take(8)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ingredient_title), style = MaterialTheme.typography.titleSmall)
            if (selected != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(selected.name, style = MaterialTheme.typography.titleMedium)
                        if (selected.archived) {
                            Text(stringResource(R.string.ingredient_archived), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit)) }
                }
            } else {
                AppTextField(
                    label = stringResource(R.string.ingredient_product),
                    value = row.query,
                    onValueChange = onQuery,
                    errorRes = productError,
                    hint = stringResource(R.string.ingredient_find).takeIf { row.query.isEmpty() && productError == null },
                )
                if (needle.isNotEmpty() && matches.isEmpty()) {
                    Text(stringResource(R.string.ingredient_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                matches.forEach { product ->
                    TextButton(
                        onClick = { onPick(product) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(product.name, modifier = Modifier.fillMaxWidth()) }
                }
            }
            AppTextField(
                label = stringResource(R.string.ingredient_grams),
                value = row.grams,
                onValueChange = onGrams,
                errorRes = gramsError,
                keyboardType = KeyboardType.Decimal,
            )
            TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ingredient_remove), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private val RU = java.util.Locale.forLanguageTag("ru")

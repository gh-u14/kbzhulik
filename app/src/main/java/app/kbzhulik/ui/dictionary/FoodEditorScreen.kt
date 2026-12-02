package app.kbzhulik.ui.dictionary

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.Format
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.DangerButton
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.messageRes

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
    if (state.kind == FoodKind.Recipe) {
        RecipePreview(state)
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
            keyboardType = KeyboardType.Decimal,
        )
        MacroRow(state, vm, ::error)
    } else {
        RecipeSection(state, vm, ::error)
    }
    if (state.existingId != null) {
        DangerButton(stringResource(R.string.archive), vm::requestArchive, enabled = !state.busy)
    }
}

@Composable
private fun MacroRow(state: FoodEditorUiState, vm: FoodEditorViewModel, error: (String) -> Int?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MacroField(
            caption = stringResource(R.string.macro_protein),
            value = state.protein,
            onValueChange = vm::onProtein,
            errorRes = error(FormKeys.PROTEIN),
            modifier = Modifier.weight(1f),
        )
        MacroField(
            caption = stringResource(R.string.macro_fat),
            value = state.fat,
            onValueChange = vm::onFat,
            errorRes = error(FormKeys.FAT),
            modifier = Modifier.weight(1f),
        )
        MacroField(
            caption = stringResource(R.string.macro_carbs),
            value = state.carbs,
            onValueChange = vm::onCarbs,
            errorRes = error(FormKeys.CARBS),
            modifier = Modifier.weight(1f),
            imeAction = ImeAction.Done,
        )
    }
}

@Composable
private fun MacroField(
    caption: String,
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes errorRes: Int?,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
) {
    val errorText = errorRes?.let { stringResource(it) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = caption
                    if (errorText != null) error(errorText)
                },
            isError = errorText != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        )
        Text(
            text = caption,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (errorText != null) {
            Text(
                text = errorText,
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecipeSection(state: FoodEditorUiState, vm: FoodEditorViewModel, error: (String) -> Int?) {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipePreview(state: FoodEditorUiState) {
    var whole by rememberSaveable { mutableStateOf(true) }
    val nutrients = state.recipePreview?.let { if (whole) it.total else it.per100 }
    val empty = stringResource(R.string.value_unavailable)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NutrientCell(R.string.total_kcal, nutrients?.let { Format.kcal(it.kcal) } ?: empty)
        NutrientCell(R.string.total_protein, nutrients?.let { Format.macro(it.protein) } ?: empty)
        NutrientCell(R.string.total_fat, nutrients?.let { Format.macro(it.fat) } ?: empty)
        NutrientCell(R.string.total_carbs, nutrients?.let { Format.macro(it.carbs) } ?: empty)
    }
    val options = listOf(true to R.string.recipe_scope_whole, false to R.string.recipe_scope_100)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (isWhole, label) ->
            SegmentedButton(
                selected = whole == isWhole,
                onClick = { whole = isWhole },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun RowScope.NutrientCell(labelRes: Int, value: String) {
    Card(
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            Modifier.padding(horizontal = 4.dp, vertical = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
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
        products.filter { !it.archived && it.name.lowercase(RU).contains(needle) }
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
                ProductMatches(matches, onPick)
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

@Composable
private fun ProductMatches(matches: List<FoodSummary>, onPick: (FoodSummary) -> Unit) {
    if (matches.isEmpty()) return
    val rows: @Composable () -> Unit = {
        matches.forEach { product ->
            TextButton(
                onClick = { onPick(product) },
                modifier = Modifier.fillMaxWidth().heightIn(min = MatchRowHeight),
            ) { Text(product.name, modifier = Modifier.fillMaxWidth()) }
        }
    }
    if (matches.size > MatchWindowRows) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(MatchRowHeight * MatchWindowRows)
                .nestedScroll(HoldParentScroll)
                .verticalScroll(rememberScrollState()),
        ) { rows() }
    } else {
        rows()
    }
}

private val RU = java.util.Locale.forLanguageTag("ru")
private val MatchRowHeight = 48.dp
private const val MatchWindowRows = 5

/** Остаток прокрутки списка продуктов не отдаётся экрану. */
private val HoldParentScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

package app.kbzhulik.ui.dictionary

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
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
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.DangerButton
import app.kbzhulik.ui.common.DangerTextButton
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SearchField
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.messageRes
import app.kbzhulik.ui.theme.AppSpacing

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
        formError = state.formError,
        bottomBar = if (state.ready) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.save),
                    onClick = viewModel::submit,
                    enabled = !state.busy && state.result == null,
                )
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
                    shape = SegmentedButtonDefaults.itemShape(index, kinds.size, MaterialTheme.shapes.large),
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
        AppTextField(
            label = stringResource(R.string.package_grams),
            value = state.packageGrams,
            onValueChange = vm::onPackageGrams,
            errorRes = error(FormKeys.PACKAGE_GRAMS),
            hint = stringResource(R.string.package_grams_hint),
            keyboardType = KeyboardType.Decimal,
        )
        TagsField(state.tags, vm::onTags, ImeAction.Done)
    } else {
        TagsField(state.tags, vm::onTags, ImeAction.Next)
        Column(
            Modifier.padding(top = AppSpacing.section - AppSpacing.group),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
        ) {
            RecipeSection(state, vm, ::error)
        }
    }
    if (state.existingId != null) {
        DangerButton(stringResource(R.string.archive), vm::requestArchive, enabled = !state.busy && state.result == null)
    }
}

@Composable
private fun TagsField(value: String, onValueChange: (String) -> Unit, imeAction: ImeAction) {
    AppTextField(
        label = stringResource(R.string.food_tags),
        value = value,
        onValueChange = onValueChange,
        hint = stringResource(R.string.food_tags_hint),
        imeAction = imeAction,
    )
}

@Composable
private fun MacroRow(state: FoodEditorUiState, vm: FoodEditorViewModel, error: (String) -> Int?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppSpacing.related), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = caption
                    if (errorText != null) error(errorText)
                },
            textStyle = MaterialTheme.typography.bodyLarge,
            isError = errorText != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
            shape = MaterialTheme.shapes.medium,
        )
        Text(
            text = caption,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            style = MaterialTheme.typography.bodySmall,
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
    val needsProduct = state.products.all { it.archived }
    val ingredientsError = error(FormKeys.INGREDIENTS)
    if (state.rows.isEmpty() && ingredientsError == null) {
        CenteredMessage(
            stringResource(if (needsProduct) R.string.need_product_first else R.string.ingredients_empty),
            icon = AppIcons.ChefHat,
        )
    } else if (needsProduct) {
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
    ingredientsError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    SecondaryButton(stringResource(R.string.ingredient_add), vm::addRow)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipePreview(state: FoodEditorUiState) {
    var whole by rememberSaveable { mutableStateOf(true) }
    val nutrients = state.recipePreview?.let { if (whole) it.total else it.per100 }
    NutrientTotals(nutrients)
    val options = listOf(true to R.string.recipe_scope_whole, false to R.string.recipe_scope_100)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (isWhole, label) ->
            SegmentedButton(
                selected = whole == isWhole,
                onClick = { whole = isWhole },
                shape = SegmentedButtonDefaults.itemShape(index, options.size, MaterialTheme.shapes.large),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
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
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            Text(stringResource(R.string.ingredient_title), style = MaterialTheme.typography.titleMedium)
            if (selected != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                    Column(Modifier.weight(1f)) {
                        Text(selected.name, style = MaterialTheme.typography.titleSmall)
                        if (selected.archived) {
                            Text(stringResource(R.string.ingredient_archived), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit)) }
                }
            } else {
                SearchField(
                    label = stringResource(R.string.ingredient_product),
                    imeAction = ImeAction.Next,
                    value = row.query,
                    onValueChange = onQuery,
                    errorRes = productError,
                    hint = stringResource(R.string.ingredient_find).takeIf { row.query.isEmpty() && productError == null },
                )
                if (needle.isNotEmpty() && matches.isEmpty() && productError == null) {
                    CenteredMessage(stringResource(R.string.ingredient_none), icon = AppIcons.SearchX)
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
            DangerTextButton(stringResource(R.string.ingredient_remove), onRemove)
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
            ) { Text(product.name, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall) }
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

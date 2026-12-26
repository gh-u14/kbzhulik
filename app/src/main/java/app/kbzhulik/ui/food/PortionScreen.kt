package app.kbzhulik.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import app.kbzhulik.ui.common.AppIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.PortionIngredient
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.FoodRow
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.addFeedback
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.NutrientAccent

@Composable
fun PortionScreen(viewModel: PortionViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(state.done) {
        if (state.done) {
            if (viewModel.consumeAddFeedback()) view.addFeedback(state.goalReached)
            onDone()
        }
    }

    val food = state.food
    FlowScreen(
        title = stringResource(R.string.portion_title),
        onBack = onBack,
        formError = state.formError,
        keepButtonAboveIme = food?.kind == FoodKind.Recipe,
        bottomBar = if (food != null) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.portion_add),
                    onClick = viewModel::submit,
                    enabled = !state.busy && !state.done && state.composition.errors.isEmpty(),
                )
            }
        } else {
            null
        },
    ) {
        when {
            state.loading -> CenteredMessage(stringResource(R.string.loading))
            food == null -> CenteredMessage(stringResource(R.string.portion_not_found), isError = true)
            else -> {
                Text(stringResource(R.string.date_line, DateKeys.formatLong(viewModel.dateKey)))
                NutrientTotals(state.preview, dayBase = state.dayBase)
                FoodRow(food.kind, food.name)
                PortionAmountFields(
                    grams = state.grams,
                    share = state.share,
                    gramsError = state.gramsError,
                    shareError = state.shareError,
                    shareHint = portionShareHint(food.kind, food.shareGrams),
                    suggestedGrams = state.suggestedGrams,
                    onGrams = viewModel::onGrams,
                    onShare = viewModel::onShare,
                )
                PortionComposition(
                    state.ingredients, state.composition, viewModel::onIngredient, viewModel::resetComposition,
                    initiallyEditable = true,
                )
                if (state.preview == null && state.composition.errors.isEmpty()) {
                    Text(
                        stringResource(
                            if (state.grams.isNotBlank() || state.share.isNotBlank()) {
                                R.string.portion_hint_invalid
                            } else {
                                R.string.portion_hint_enter
                            },
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun PortionAmountFields(
    grams: String,
    share: String,
    gramsError: Int?,
    shareError: Int?,
    shareHint: String,
    onGrams: (String) -> Unit,
    onShare: (String) -> Unit,
    suggestedGrams: String? = null,
    canFillFullPortion: Boolean = true,
) {
    PortionMassField(grams, gramsError, suggestedGrams, onGrams)
    AppTextField(
        label = stringResource(R.string.portion_share_label),
        value = share,
        onValueChange = onShare,
        errorRes = shareError,
        hint = shareHint,
        trailingIcon = if (canFillFullPortion) {
            {
                val description = stringResource(R.string.portion_full_description)
                FilledTonalButton(
                    onClick = { onShare("100") },
                    modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = description },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.portion_full_label), maxLines = 1)
                }
            }
        } else null,
        keyboardType = KeyboardType.Decimal,
        imeAction = ImeAction.Done,
    )
}

@Composable
fun portionShareHint(kind: FoodKind, unitGrams: Double?): String = when {
    unitGrams == null || !(unitGrams > 0.0) -> stringResource(R.string.portion_share_unknown)
    kind == FoodKind.Recipe -> stringResource(R.string.portion_share_recipe)
    else -> stringResource(R.string.portion_share_product, Format.inputNumber(unitGrams))
}

@Composable
internal fun PortionComposition(
    rows: List<PortionIngredient>,
    draft: CompositionDraft,
    onIngredient: (Int, String) -> Unit,
    onReset: () -> Unit,
    initiallyEditable: Boolean,
    foodId: String? = null,
) {
    var editable by rememberSaveable(foodId) { mutableStateOf(initiallyEditable) }
    if (rows.isEmpty()) return
    Column(Modifier.padding(top = AppSpacing.section - AppSpacing.group)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.portion_composition), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (!editable) IconButton(onClick = { editable = true }) {
                Icon(AppIcons.Pencil, stringResource(R.string.composition_edit))
            }
        }
        if (editable) {
            TextButton(onClick = onReset, enabled = draft.custom != null || draft.errors.isNotEmpty()) { Text(stringResource(R.string.composition_reset)) }
        }
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(stringResource(R.string.ingredient_product), Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.portion_recipe_mass), style = MaterialTheme.typography.labelLarge)
        }
        HorizontalDivider()
        rows.forEachIndexed { index, row ->
            val invalid = index in draft.errors
            Row(Modifier.padding(top = AppSpacing.group), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.name,
                    Modifier.weight(1f).padding(end = AppSpacing.group),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (editable) {
                    val description = stringResource(R.string.composition_grams, row.name)
                    TextField(
                        value = draft.inputs[index] ?: Format.inputNumber(row.grams),
                        onValueChange = { onIngredient(index, it) },
                        modifier = Modifier.width(112.dp).semantics { contentDescription = description },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        singleLine = true,
                        isError = invalid,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End),
                    )
                } else Text(
                    Format.macro(row.grams),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (invalid) {
                Text(stringResource(R.string.err_invalid_ingredient_weight), color = MaterialTheme.colorScheme.error)
                return@forEachIndexed
            }
            val values = row.nutrients
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                IngredientValue(NutrientAccent.Calories, stringResource(R.string.ingredient_calories, Format.kcal(values.kcal)))
                IngredientValue(NutrientAccent.Protein, stringResource(R.string.ingredient_protein, Format.macro(values.protein)))
                IngredientValue(NutrientAccent.Fat, stringResource(R.string.ingredient_fat, Format.macro(values.fat)))
                IngredientValue(NutrientAccent.Carbs, stringResource(R.string.ingredient_carbs, Format.macro(values.carbs)))
            }
        }
    }
}

@Composable
private fun IngredientValue(accent: NutrientAccent, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        Spacer(Modifier.size(5.dp).background(accent.color(), CircleShape))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

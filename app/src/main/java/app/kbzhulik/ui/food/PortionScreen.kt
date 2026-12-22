package app.kbzhulik.ui.food

import androidx.compose.foundation.background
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
                    enabled = !state.busy && !state.done,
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
                PortionComposition(state.ingredients)
                if (state.preview == null) {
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
    AppTextField(
        label = stringResource(R.string.portion_grams_label),
        value = grams,
        onValueChange = onGrams,
        trailingIcon = if (grams.isEmpty() && suggestedGrams != null) {
            {
                FilledTonalButton(
                    onClick = { onGrams(suggestedGrams) },
                    modifier = Modifier.padding(end = 8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.grams_value, suggestedGrams), maxLines = 1)
                }
            }
        } else null,
        errorRes = gramsError,
        keyboardType = KeyboardType.Decimal,
        imeAction = ImeAction.Next,
    )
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
internal fun PortionComposition(rows: List<PortionIngredient>) {
    if (rows.isEmpty()) return
    Column(Modifier.padding(top = AppSpacing.section - AppSpacing.group)) {
        Text(stringResource(R.string.portion_composition), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(stringResource(R.string.ingredient_product), Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.portion_recipe_mass), style = MaterialTheme.typography.labelLarge)
        }
        HorizontalDivider()
        rows.forEach { row ->
            Row(Modifier.padding(top = AppSpacing.group)) {
                Text(
                    row.name,
                    Modifier.weight(1f).padding(end = AppSpacing.group).alignByBaseline(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    Format.macro(row.grams),
                    Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

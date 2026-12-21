package app.kbzhulik.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.PortionIngredient
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.FoodRow
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.NutrientAccent

@Composable
fun EntryEditorScreen(
    service: DiaryService,
    viewModel: EntryEditorViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onPickOther: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(state.done) {
        if (state.done) {
            if (viewModel.consumeGoalFeedback()) view.haptic(HapticEvent.Goal)
            onDone()
        }
    }

    val entry = state.entry
    if (entry?.manual != null) {
        ManualMealScreen(service, entry.date, entry, onBack, onDone)
        return
    }
    FlowScreen(
        title = stringResource(R.string.entry_title),
        onBack = onBack,
        formError = state.formError,
        keepButtonAboveIme = true,
        bottomBar = if (entry != null) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.save),
                    onClick = viewModel::submit,
                    enabled = !state.busy && !state.done,
                )
            }
        } else {
            null
        },
    ) {
        val chosen = state.chosen
        when {
            state.loading -> CenteredMessage(stringResource(R.string.loading))
            entry == null || chosen == null -> CenteredMessage(stringResource(R.string.entry_not_found), isError = true)
            else -> {
                Text(stringResource(R.string.date_line, DateKeys.formatLong(entry.date)))
                NutrientTotals(state.preview, dayBase = state.dayBase)
                FoodRow(chosen.kind, chosen.name)
                SecondaryButton(stringResource(R.string.entry_pick_other), onPickOther)
                PortionAmountFields(
                    grams = state.grams,
                    share = state.share,
                    gramsError = state.gramsError,
                    shareError = state.shareError,
                    shareHint = portionShareHint(chosen.kind, state.activeUnit),
                    onGrams = viewModel::onGrams,
                    onShare = viewModel::onShare,
                    canFillFullPortion = state.activeUnit != null,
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
private fun PortionComposition(rows: List<PortionIngredient>) {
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

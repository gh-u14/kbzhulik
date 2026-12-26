package app.kbzhulik.ui.food

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.FoodRow
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.haptic

@Composable
fun EntryEditorScreen(
    service: DiaryService,
    viewModel: EntryEditorViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onPickOther: () -> Unit,
    onFoodStatistics: (FoodKind, String) -> Unit,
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
    val chosen = state.chosen
    FlowScreen(
        title = stringResource(R.string.entry_title),
        onBack = onBack,
        actions = {
            if (entry != null && chosen != null && !state.loading) {
                IconButton(
                    enabled = !state.busy && !state.done && state.composition.errors.isEmpty(),
                    onClick = { onFoodStatistics(chosen.kind, chosen.id) },
                ) {
                    Icon(AppIcons.ChartColumn, stringResource(R.string.food_stats_open, chosen.name))
                }
            }
        },
        formError = state.formError,
        keepButtonAboveIme = true,
        bottomBar = if (entry != null) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.save),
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
                PortionComposition(
                    state.ingredients, state.composition, viewModel::onIngredient, viewModel::resetComposition,
                    initiallyEditable = false, foodId = chosen.id,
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

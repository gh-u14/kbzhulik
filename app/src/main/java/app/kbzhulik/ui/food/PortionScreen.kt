package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Format
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.FoodRow
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton

@Composable
fun PortionScreen(viewModel: PortionViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(state.done) {
        if (state.done) {
            if (viewModel.consumeAddFeedback()) view.haptic(HapticEvent.Food)
            onDone()
        }
    }

    val food = state.food
    FlowScreen(
        title = stringResource(R.string.portion_title),
        onBack = onBack,
        formError = state.formError,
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
                NutrientTotals(state.preview)
                FoodRow(food.kind, food.name)
                PortionAmountFields(
                    grams = state.grams,
                    share = state.share,
                    gramsError = state.gramsError,
                    shareError = state.shareError,
                    shareHint = portionShareHint(food.kind, food.shareGrams),
                    onGrams = viewModel::onGrams,
                    onShare = viewModel::onShare,
                )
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
    canFillFullPortion: Boolean = true,
) {
    AppTextField(
        label = stringResource(R.string.portion_grams_label),
        value = grams,
        onValueChange = onGrams,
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

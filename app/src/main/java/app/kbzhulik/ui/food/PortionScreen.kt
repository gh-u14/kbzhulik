package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.KindBadge
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.nutrientLine

@Composable
fun PortionScreen(viewModel: PortionViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }

    val food = state.food
    FlowScreen(
        title = stringResource(R.string.portion_title),
        onBack = onBack,
        bottomBar = if (food != null) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.portion_add),
                    onClick = viewModel::submit,
                    enabled = !state.busy,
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
                SelectedFood(food.kind, food.name)
                AppTextField(
                    label = stringResource(R.string.portion_grams_label),
                    value = state.grams,
                    onValueChange = viewModel::onGrams,
                    errorRes = state.gramsError,
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                )
                PortionPreview(state.preview, state.grams.isNotBlank())
                state.formError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun SelectedFood(kind: FoodKind, name: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindBadge(kind)
        Text(name, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun PortionPreview(preview: Nutrients?, hasInput: Boolean) {
    if (preview != null) {
        Text(stringResource(R.string.portion_preview, nutrientLine(preview)), style = MaterialTheme.typography.bodyLarge)
    } else {
        Text(
            stringResource(if (hasInput) R.string.portion_hint_invalid else R.string.portion_hint_enter),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

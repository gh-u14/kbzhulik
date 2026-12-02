package app.kbzhulik.ui.food

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.ui.common.AppTextField
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton

@Composable
fun EntryEditorScreen(
    viewModel: EntryEditorViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onPickOther: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }

    val entry = state.entry
    FlowScreen(
        title = stringResource(R.string.entry_title),
        onBack = onBack,
        bottomBar = if (entry != null) {
            {
                PrimaryButton(
                    text = stringResource(if (state.busy) R.string.saving else R.string.save),
                    onClick = viewModel::submit,
                    enabled = !state.busy,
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
                SelectedFood(chosen.kind, chosen.name)
                SecondaryButton(stringResource(R.string.entry_pick_other), onPickOther)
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

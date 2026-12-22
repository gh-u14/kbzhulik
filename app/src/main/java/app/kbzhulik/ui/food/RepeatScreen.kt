package app.kbzhulik.ui.food

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.addFeedback
import app.kbzhulik.ui.theme.AppSpacing

@Composable
internal fun RepeatScreen(viewModel: RepeatViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(state.done) {
        if (state.done) {
            view.addFeedback(state.goalReached)
            onDone()
        }
    }
    val portion = state.portion
    BackHandler(enabled = state.busy) {}
    FlowScreen(
        title = stringResource(R.string.repeat_today),
        onBack = { if (!state.busy) onBack() },
        keepButtonAboveIme = true,
        formError = state.error.takeIf { portion != null },
        bottomBar = if (portion == null) null else {
            {
                PrimaryButton(
                    stringResource(if (state.busy) R.string.saving else R.string.portion_add),
                    viewModel::submit, enabled = portion.grams != null && !state.busy && !state.done,
                )
            }
        },
    ) {
        when {
            state.loading -> CenteredMessage(stringResource(R.string.loading))
            portion == null -> CenteredMessage(stringResource(state.error ?: R.string.entry_not_found), isError = true)
            else -> {
                NutrientTotals(portion.nutrients)
                val column = Modifier.width(132.dp)
                val header = stringResource(if (state.percent) R.string.repeat_share else R.string.ingredient_grams)
                val switch = stringResource(R.string.repeat_switch)
                val unit = if (portion.unitGrams == null) stringResource(R.string.ingredient_grams) else header
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.food_name), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    TextButton(
                        onClick = viewModel::toggle,
                        modifier = column.semantics { contentDescription = "$header. $switch" },
                        enabled = !state.busy,
                    ) {
                        Text("$header ⇄")
                    }
                }
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(portion.source.nameSnapshot, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = portion.text, onValueChange = viewModel::edit,
                        modifier = column.semantics { contentDescription = unit },
                        singleLine = true, enabled = !state.busy, isError = portion.grams == null,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                        suffix = if (portion.unitGrams == null) ({ Text(stringResource(R.string.goals_g)) }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    )
                }
                if (portion.grams == null) {
                    Text(stringResource(R.string.portion_hint_invalid), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

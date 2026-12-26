package app.kbzhulik.ui.food

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.addFeedback
import app.kbzhulik.ui.theme.AppSpacing

@OptIn(ExperimentalMaterial3Api::class)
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
    BackHandler(enabled = state.busy) {}
    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopAppBar(
            title = { Text(stringResource(R.string.repeat_today)) },
            navigationIcon = {
                IconButton(onClick = onBack, enabled = !state.busy) {
                    Icon(AppIcons.ArrowLeft, stringResource(R.string.back))
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        when {
            state.loading -> CenteredMessage(stringResource(R.string.loading))
            state.rows.isEmpty() -> CenteredMessage(stringResource(state.error ?: R.string.entry_not_found), isError = true)
            else -> Column(
                Modifier.weight(1f).padding(horizontal = AppSpacing.screen, vertical = AppSpacing.group),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
            ) {
                NutrientTotals(state.total, dayBase = state.dayBase)
                RepeatTable(state, viewModel, Modifier.weight(1f))
                state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                PrimaryButton(
                    stringResource(if (state.busy) R.string.saving else R.string.repeat_add_all),
                    viewModel::submit, enabled = state.canSubmit,
                )
            }
        }
    }
}

@Composable
private fun RepeatTable(state: RepeatState, viewModel: RepeatViewModel, modifier: Modifier) {
    val column = Modifier.width(124.dp)
    val header = stringResource(if (state.percent) R.string.repeat_share else R.string.ingredient_grams)
    val switch = stringResource(R.string.repeat_switch)
    val multiple = state.rows.size > 1
    val ids = state.rows.map { it.source.id }
    val focus = remember(ids) { ids.map { FocusRequester() } }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.food_name), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton(
                onClick = viewModel::toggle,
                modifier = column.semantics { contentDescription = "$header. $switch" },
                enabled = !state.busy,
            ) { Text("$header ⇄") }
            if (multiple) Spacer(Modifier.width(48.dp))
        }
        HorizontalDivider()
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = AppSpacing.group),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
        ) {
            state.rows.forEachIndexed { index, portion ->
                val id = portion.source.id
                key(id) {
                    val unit = if (portion.unitGrams == null) stringResource(R.string.ingredient_grams) else header
                    val next = focus.getOrNull(index + 1)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            portion.source.nameSnapshot, Modifier.weight(1f).padding(end = AppSpacing.group),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        OutlinedTextField(
                            value = portion.text, onValueChange = { viewModel.edit(id, it) },
                            modifier = column.focusRequester(focus[index]).semantics { contentDescription = unit },
                            singleLine = true, enabled = !state.busy, isError = portion.grams == null,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                            suffix = if (portion.unitGrams == null) ({ Text(stringResource(R.string.goals_g)) }) else null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = if (next == null) ImeAction.Done else ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(onNext = { next?.requestFocus() }),
                        )
                        if (multiple) {
                            IconButton(onClick = { viewModel.remove(id) }, enabled = !state.busy, modifier = Modifier.width(48.dp)) {
                                Icon(AppIcons.X, stringResource(R.string.repeat_remove, portion.source.nameSnapshot))
                            }
                        }
                    }
                    if (portion.grams == null) {
                        Text(stringResource(R.string.portion_hint_invalid), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

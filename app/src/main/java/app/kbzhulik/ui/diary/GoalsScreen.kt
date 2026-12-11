package app.kbzhulik.ui.diary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.kbzhulik.R
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.*
import app.kbzhulik.ui.theme.AppSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun GoalsScreen(date: String, service: DiaryService, onToday: (String) -> Unit, onBack: () -> Unit) {
    var goals by remember { mutableStateOf<Map<NutrientMetric, GoalCondition>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(DateKeys.today()) }
    var editing by rememberSaveable { mutableStateOf<NutrientMetric?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        today = DateKeys.today()
        revision++
    }
    LaunchedEffect(date, revision) {
        loadFailed = false
        try {
            goals = service.goalsOn(date)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            goals = null
            loadFailed = true
        }
    }

    val metric = editing
    val current = goals
    val cancel = { if (!saving) { editing = null; saveError = null } }
    if (metric != null && date == today && current != null) {
        BackHandler(onBack = cancel)
        GoalEditor(metric, date, current[metric] ?: GoalCondition(GoalMode.None), saving, saveError, cancel) { condition ->
            if (!saving) {
                saving = true
                saveError = null
                scope.launch {
                    try {
                        service.setGoal(metric, condition, expectedDate = date)
                        editing = null
                        revision++
                        goals = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        saveError = e.messageRes(R.string.save_failed)
                        today = DateKeys.today()
                    } finally {
                        saving = false
                    }
                }
            }
        }
        return
    }

    FlowScreen(stringResource(R.string.goals), onBack) {
        Text(DateKeys.formatLong(date), style = MaterialTheme.typography.titleMedium)
        when {
            loadFailed -> ErrorWithRetry(R.string.goals_read_error) { revision++ }
            current == null -> CenteredMessage(stringResource(R.string.loading))
            else -> {
                NutrientMetric.entries.forEach { nutrient ->
                    val condition = current[nutrient] ?: GoalCondition(GoalMode.None)
                    val content: @Composable ColumnScope.() -> Unit = {
                        Text(stringResource(nutrient.label), style = MaterialTheme.typography.titleMedium)
                        Text(condition.description(nutrient))
                    }
                    if (date == today) {
                        Card(onClick = { today = DateKeys.today(); editing = nutrient }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(AppSpacing.screen), content = content)
                        }
                    } else {
                        AppCard(content = content)
                    }
                }
                if (date != today) SecondaryButton(stringResource(R.string.goals_today), { onToday(DateKeys.today()) })
            }
        }
    }
}

private val NutrientMetric.label get() = when (this) {
    NutrientMetric.Calories -> R.string.goals_calories
    NutrientMetric.Protein -> R.string.goals_protein
    NutrientMetric.Fat -> R.string.goals_fat
    NutrientMetric.Carbs -> R.string.goals_carbs
}

private val GoalMode.label get() = when (this) {
    GoalMode.None -> R.string.goals_none
    GoalMode.Minimum -> R.string.goals_min
    GoalMode.Maximum -> R.string.goals_max
    GoalMode.Range -> R.string.goals_range
}

private val NutrientMetric.unit get() = if (this == NutrientMetric.Calories) R.string.total_kcal else R.string.goals_g

private fun Double?.fieldText() = this?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()?.replace('.', ',').orEmpty()

@Composable
private fun GoalCondition.description(metric: NutrientMetric): String {
    val unit = stringResource(metric.unit)
    return when (mode) {
        GoalMode.None -> stringResource(mode.label)
        GoalMode.Minimum -> stringResource(R.string.goals_single, stringResource(mode.label), lower.fieldText(), unit)
        GoalMode.Maximum -> stringResource(R.string.goals_single, stringResource(mode.label), upper.fieldText(), unit)
        GoalMode.Range -> stringResource(R.string.goals_interval, lower.fieldText(), upper.fieldText(), unit)
    }
}

@Composable
private fun GoalEditor(
    metric: NutrientMetric, date: String, initial: GoalCondition, saving: Boolean, saveError: Int?,
    onCancel: () -> Unit, onSave: (GoalCondition) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(initial.mode) }
    var lower by rememberSaveable { mutableStateOf(initial.lower.fieldText()) }
    var upper by rememberSaveable { mutableStateOf(initial.upper.fieldText()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val hasLower = mode == GoalMode.Minimum || mode == GoalMode.Range
    val hasUpper = mode == GoalMode.Maximum || mode == GoalMode.Range
    val low = if (hasLower) DecimalInput.parse(lower, NumberKind.Positive) else null
    val high = if (hasUpper) DecimalInput.parse(upper, NumberKind.Positive) else null
    val condition = GoalCondition(mode, (low as? ParseResult.Ok)?.value, (high as? ParseResult.Ok)?.value)
    val reversed = condition.lower != null && condition.upper != null && condition.lower > condition.upper
    FlowScreen(stringResource(metric.label), onCancel, formError = saveError) {
        Text(stringResource(R.string.goals_since, DateKeys.formatLong(date)))
        Column(Modifier.selectableGroup()) {
            GoalMode.entries.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().selectable(mode == option, enabled = !saving, role = Role.RadioButton) {
                        mode = option
                        submitted = false
                    }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(mode == option, onClick = null)
                    Text(stringResource(option.label), Modifier.padding(start = 12.dp))
                }
            }
        }
        val unit = stringResource(metric.unit)
        if (hasLower) AppTextField(
            stringResource(R.string.goals_lower, unit), lower, { lower = it },
            errorRes = if (submitted) (low as? ParseResult.Error)?.error?.messageRes() else null,
            keyboardType = KeyboardType.Decimal,
        )
        if (hasUpper) AppTextField(
            stringResource(R.string.goals_upper, unit), upper, { upper = it },
            errorRes = when {
                !submitted -> null
                reversed -> R.string.goals_reversed
                else -> (high as? ParseResult.Error)?.error?.messageRes()
            },
            keyboardType = KeyboardType.Decimal,
        )
        PrimaryButton(stringResource(R.string.save), {
            submitted = true
            if (condition.isValid()) onSave(condition)
        }, enabled = !saving)
        SecondaryButton(stringResource(R.string.cancel), onCancel, Modifier.fillMaxWidth(), enabled = !saving)
    }
}

package app.kbzhulik.ui.diary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.kbzhulik.R
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.*
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.NutrientAccent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class GoalDay(val conditions: Map<NutrientMetric, GoalCondition>, val totals: Nutrients?)

@Composable
internal fun GoalsScreen(date: String, service: DiaryService, onToday: (String) -> Unit, onStatistics: () -> Unit, onBack: () -> Unit) {
    var goals by remember(date) { mutableStateOf<GoalDay?>(null) }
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
            val totals = service.loadDay(date).goalTotals()
            goals = GoalDay(service.goalsOn(date), totals)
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
    if (metric != null && current != null) {
        BackHandler(onBack = cancel)
        GoalEditor(metric, date, current.conditions[metric] ?: GoalCondition(GoalMode.None), saving, saveError, cancel) { condition ->
            if (!saving) {
                saving = true
                saveError = null
                scope.launch {
                    try {
                        service.setGoal(metric, condition, date = date)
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

    FlowScreen(stringResource(R.string.goals), onBack, actions = { GoalStatisticsButton(onStatistics) }) {
        Text(DateKeys.formatLong(date), style = MaterialTheme.typography.titleMedium)
        when {
            loadFailed -> ErrorWithRetry(R.string.goals_read_error) { revision++ }
            current == null -> CenteredMessage(stringResource(R.string.loading))
            else -> {
                NutrientMetric.entries.forEach { nutrient ->
                    GoalCard(
                        nutrient, current.conditions[nutrient] ?: GoalCondition(GoalMode.None),
                        current.totals?.let(nutrient::valueIn), completed = date < today,
                        onEdit = { editing = nutrient },
                    )
                }
                GoalLegend()
                if (date != today) SecondaryButton(stringResource(R.string.goals_today), { onToday(DateKeys.today()) })
            }
        }
    }
}

@Composable
private fun GoalLegend() {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            Text(stringResource(R.string.goals_legend), style = MaterialTheme.typography.titleMedium)
            GoalStatus.entries.forEach { status ->
                val label = status.descriptionRes ?: return@forEach
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                    GoalSign(status, Modifier.size(16.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(stringResource(R.string.goal_limit_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun GoalCard(
    metric: NutrientMetric, condition: GoalCondition, value: Double?, completed: Boolean, onEdit: () -> Unit,
) {
    val progress = goalProgress(condition, value, completed)
    val hasGoal = condition.mode != GoalMode.None
    Card(
        onClick = onEdit, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(
                    Modifier.padding(end = AppSpacing.group),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.related),
                ) {
                    Text(stringResource(metric.label), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                    progress.status.descriptionRes?.let { label ->
                        val description = stringResource(label)
                        GoalSign(progress.status, Modifier.size(16.dp).semantics { contentDescription = description })
                    }
                }
                Text(
                    stringResource(if (hasGoal) R.string.edit else R.string.goals_set),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                if (value == null) stringResource(R.string.value_unavailable) else metric.amount(value),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (hasGoal) Text(condition.description(metric), style = MaterialTheme.typography.bodyMedium)
            GoalLine(metric, progress)
            val difference = progress.difference
            Text(
                if (difference == null) stringResource(progress.message)
                else stringResource(progress.message, metric.amount(difference)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NutrientMetric.amount(value: Double): String {
    val calories = this == NutrientMetric.Calories
    val text = if (calories) Format.kcal(value) else Format.macro(value).removeSuffix(",0")
    val unitText = stringResource(unit)
    return if (value > 0 && text == "0") {
        stringResource(R.string.goals_small_value, if (calories) Format.kcal(1.0) else Format.macro(0.1), unitText)
    } else stringResource(R.string.goals_value, text, unitText)
}

@Composable
private fun GoalLine(metric: NutrientMetric, progress: GoalProgress) {
    val accent = when (metric) {
        NutrientMetric.Calories -> NutrientAccent.Calories
        NutrientMetric.Protein -> NutrientAccent.Protein
        NutrientMetric.Fat -> NutrientAccent.Fat
        NutrientMetric.Carbs -> NutrientAccent.Carbs
    }.color()
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val thickness = 8.dp.toPx()
        val top = Offset(0f, center.y - thickness / 2)
        val track = size.copy(height = thickness)
        val radius = CornerRadius(thickness / 2)
        drawRoundRect(accent.copy(alpha = 0.2f), top, track, radius)
        drawRoundRect(accent, top, track.copy(width = size.width * progress.fraction), radius)
        progress.marker?.let {
            val stroke = 2.dp.toPx()
            val x = (it * size.width).coerceIn(stroke / 2, size.width - stroke / 2)
            drawLine(ink, Offset(x, stroke / 2), Offset(x, size.height - stroke / 2), stroke, StrokeCap.Round)
        }
    }
}

internal val NutrientMetric.label get() = when (this) {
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
        Text(DateKeys.formatLong(date), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.goals_since), style = MaterialTheme.typography.bodyMedium)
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

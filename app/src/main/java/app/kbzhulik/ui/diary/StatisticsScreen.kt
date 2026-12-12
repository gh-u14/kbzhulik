package app.kbzhulik.ui.diary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.*
import app.kbzhulik.ui.completeSwipe
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.NutrientAccent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException

internal fun StatisticsPeriod.shift(date: LocalDate, step: Long): LocalDate = when (this) {
    StatisticsPeriod.Week -> date.plusWeeks(step)
    StatisticsPeriod.Month -> date.plusMonths(step)
    StatisticsPeriod.Year -> date.plusYears(step)
}

private val russian = Locale.forLanguageTag("ru")
private val dayLabel = DateTimeFormatter.ofPattern("d MMMM", russian)
private val monthLabel = DateTimeFormatter.ofPattern("LLLL", russian)
private val weekDate = DateTimeFormatter.ofPattern("dd.MM.yyyy", russian)

internal fun StatisticsPeriod.caption(date: LocalDate): String = when (this) {
    StatisticsPeriod.Week -> dates(date).run { "${start.format(weekDate)} – ${endInclusive.format(weekDate)}" }
    StatisticsPeriod.Month -> "${date.format(monthLabel).replaceFirstChar { it.titlecase(russian) }} ${date.year}"
    StatisticsPeriod.Year -> date.year.toString()
}

internal enum class StatisticsMetric(
    val nutrient: NutrientMetric?,
    val label: Int,
    val unit: Int,
    val accent: NutrientAccent?,
) {
    Calories(NutrientMetric.Calories, R.string.total_kcal, R.string.total_kcal, NutrientAccent.Calories),
    Protein(NutrientMetric.Protein, R.string.total_protein, R.string.goals_g, NutrientAccent.Protein),
    Fat(NutrientMetric.Fat, R.string.total_fat, R.string.goals_g, NutrientAccent.Fat),
    Carbs(NutrientMetric.Carbs, R.string.total_carbs, R.string.goals_g, NutrientAccent.Carbs),
    Weight(null, R.string.diary_body_mass, R.string.stats_kg, null);

    fun average(data: DiaryStatistics) =
        if (nutrient == null) data.weight.average else data.nutrients[nutrient]?.average

    fun value(point: StatisticsPoint) =
        if (nutrient == null) point.weightKg else point.nutrients?.let(nutrient::valueIn)

    fun format(value: Double) = if (this == Calories) Format.kcal(value) else Format.macro(value)
}

@Composable
internal fun StatisticsScreen(date: String, service: DiaryService, onDay: (String) -> Unit, onBack: () -> Unit) {
    var anchor by rememberSaveable(date) { mutableStateOf(LocalDate.parse(date)) }
    var period by rememberSaveable { mutableStateOf(StatisticsPeriod.Week) }
    var metric by rememberSaveable { mutableStateOf(StatisticsMetric.Calories) }
    var revision by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { revision++ }
    val view = LocalView.current

    fun select(next: StatisticsPeriod, day: LocalDate) {
        if (day.year !in 0..9999 || (next == period && day == anchor)) return
        anchor = day
        period = next
        view.haptic(HapticEvent.Period)
    }
    fun move(step: Long) = select(period, period.shift(anchor, step))

    key(period, anchor) {
        var selection by rememberSaveable { mutableStateOf(anchor) }
        var data by remember(revision) { mutableStateOf<DiaryStatistics?>(null) }
        var failed by remember(revision) { mutableStateOf(false) }
        LaunchedEffect(revision) {
            try {
                data = service.loadStatistics(DateKeys.format(anchor), period)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
        val swipe = Modifier.pointerInput(Unit) {
            val tracker = VelocityTracker()
            var offset = 0f
            detectHorizontalDragGestures(
                onDragStart = {
                    offset = 0f
                    tracker.resetTracking()
                },
                onDragEnd = {
                    if (completeSwipe(offset, tracker.calculateVelocity().x / density)) {
                        move(if (offset > 0) -1 else 1)
                    }
                },
            ) { change, delta ->
                tracker.addPointerInputChange(change)
                offset += delta / size.width
            }
        }
        FlowScreen(stringResource(R.string.diary_statistics), onBack, modifier = swipe) {
            PeriodSelector(period, anchor, { select(it, anchor) }, ::move)
            val snapshot = data
            when {
                failed -> ErrorWithRetry(R.string.stats_error) { revision++ }
                snapshot == null -> CenteredMessage(stringResource(R.string.stats_loading))
                else -> StatisticsValues(
                    snapshot, period, metric, selection,
                    select = { metric = it },
                    pick = { selection = it },
                    open = { day ->
                        if (period == StatisticsPeriod.Year) select(StatisticsPeriod.Month, day)
                        else onDay(DateKeys.format(day))
                    },
                )
            }
        }
    }
}

@Composable
private fun PeriodSelector(
    period: StatisticsPeriod,
    date: LocalDate,
    select: (StatisticsPeriod) -> Unit,
    move: (Long) -> Unit,
) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        StatisticsPeriod.entries.forEach { option ->
            val label = when (option) {
                StatisticsPeriod.Week -> R.string.stats_week
                StatisticsPeriod.Month -> R.string.stats_month
                StatisticsPeriod.Year -> R.string.stats_year
            }
            val selected = option == period
            Surface(
                modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.large)
                    .selectable(selected, role = Role.Tab) { select(option) },
                shape = MaterialTheme.shapes.large,
                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { move(-1) }, enabled = period.shift(date, -1).year >= 0) {
            Icon(AppIcons.ChevronLeft, stringResource(R.string.stats_previous))
        }
        Text(
            period.caption(date), Modifier.weight(1f).semantics { heading() },
            textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = { move(1) }, enabled = period.shift(date, 1).year <= 9999) {
            Icon(AppIcons.ChevronRight, stringResource(R.string.stats_next))
        }
    }
}

@Composable
private fun StatisticsValues(
    data: DiaryStatistics,
    period: StatisticsPeriod,
    metric: StatisticsMetric,
    selection: LocalDate,
    select: (StatisticsMetric) -> Unit,
    pick: (LocalDate) -> Unit,
    open: (LocalDate) -> Unit,
) {
    Text(stringResource(R.string.stats_averages), style = MaterialTheme.typography.titleMedium)
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
        StatisticsMetric.entries.forEach { item ->
            val selected = item == metric
            Surface(
                modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .selectable(selected, role = Role.RadioButton) { select(item) },
                shape = MaterialTheme.shapes.small,
                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                color = if (selected) colors.primaryContainer else colors.secondaryContainer.copy(alpha = 0.88f),
            ) {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    SummaryCellText(
                        item.label, item.average(data)?.let(item::format) ?: stringResource(R.string.value_unavailable),
                        item.accent?.color() ?: colors.outline,
                    )
                }
            }
        }
    }
    if (metric.average(data) == null) {
        val message = when {
            data.foodDays == 0 && data.weight.count == 0 -> R.string.stats_empty
            metric == StatisticsMetric.Weight -> R.string.stats_no_weight
            else -> R.string.stats_no_food
        }
        CenteredMessage(stringResource(message))
        return
    }
    val yearly = period == StatisticsPeriod.Year
    val header = if (yearly) R.string.stats_months else R.string.stats_days
    val name = stringResource(metric.nutrient?.label ?: R.string.stats_mass)
    Text(stringResource(header, name, stringResource(metric.unit)), style = MaterialTheme.typography.titleMedium)
    if (metric.nutrient != null) {
        NutrientChart(data, metric, yearly, selection, pick, open)
        return
    }
    AppCard(Modifier.fillMaxWidth()) {
        data.points.forEachIndexed { index, point ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = AppSpacing.cardPadding))
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                    .padding(horizontal = AppSpacing.cardPadding, vertical = AppSpacing.group),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = point.dates.start.format(if (yearly) monthLabel else dayLabel)
                Text(label.replaceFirstChar { it.titlecase(russian) }, Modifier.weight(1f))
                Text(metric.value(point)?.let(metric::format) ?: stringResource(R.string.value_unavailable))
            }
        }
    }
}

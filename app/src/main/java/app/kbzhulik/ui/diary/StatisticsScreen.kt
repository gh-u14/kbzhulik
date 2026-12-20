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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.data.ThemePreferences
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

private val russian = Locale.forLanguageTag("ru")
private val monthLabel = DateTimeFormatter.ofPattern("LLLL", russian)
internal val statisticsDate = DateTimeFormatter.ofPattern("dd.MM.yyyy", russian)

internal fun LocalDate.monthCaption(): String =
    "${format(monthLabel).replaceFirstChar { it.titlecase(russian) }} $year"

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
internal fun StatisticsScreen(
    date: String,
    service: DiaryService,
    preferences: ThemePreferences,
    onDay: (String) -> Unit,
    onBack: () -> Unit,
) {
    val goalGradient by preferences.goalGradient.collectAsStateWithLifecycle()
    val showAverage by preferences.nutrientAverage.collectAsStateWithLifecycle()
    var today by remember(date) { mutableStateOf(LocalDate.parse(DateKeys.today())) }
    var window by rememberSaveable(date) {
        mutableStateOf(preferences.initialStatisticsSelection(today))
    }
    var chooseDates by rememberSaveable { mutableStateOf(false) }
    var metric by rememberSaveable { mutableStateOf(StatisticsMetric.Calories) }
    var interval by rememberSaveable { mutableStateOf<StatisticsInterval?>(null) }
    var visible by rememberSaveable { mutableIntStateOf(30) }
    var weightLine by rememberSaveable { mutableStateOf(WeightLine.None) }
    var groupedLine by rememberSaveable { mutableStateOf(WeightLine.None) }
    var revision by remember { mutableIntStateOf(0) }
    fun refreshToday(): LocalDate = LocalDate.parse(DateKeys.today()).also { today = it }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        refreshToday()
        revision++
    }
    val view = LocalView.current

    fun select(next: StatisticsSelection) {
        if (next == window) return
        if (next.period != window.period) preferences.setStatisticsPeriod(next.period)
        window = next
        view.haptic(HapticEvent.Period)
    }
    fun move(step: Long) = window.moved(step, refreshToday())?.let(::select)

    if (chooseDates) {
        StatisticsDateRangeDialog(
            initial = window.dates,
            today = today,
            onDismiss = { chooseDates = false },
            onSelected = { range ->
                select(StatisticsSelection(StatisticsPeriod.Custom, range.endInclusive, range.start))
                chooseDates = false
            },
        )
    }

    key(window) {
        val period = window.period
        var selection by rememberSaveable { mutableStateOf(window.anchor) }
        var first by rememberSaveable(interval) { mutableStateOf<Int?>(null) }
        var data by remember(revision, today) { mutableStateOf<DiaryStatistics?>(null) }
        var failed by remember(revision, today) { mutableStateOf(false) }
        LaunchedEffect(revision, today) {
            try {
                data = service.loadStatistics(window, DateKeys.format(today))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
        val swipe = Modifier.pointerInput(today) {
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
            PeriodSelector(
                window, today,
                select = { select(window.choose(it, refreshToday())) },
                chooseDates = { refreshToday(); chooseDates = true },
                move = { move(it) },
            )
            val snapshot = data
            when {
                failed -> ErrorWithRetry(R.string.stats_error) { revision++ }
                snapshot == null -> CenteredMessage(stringResource(R.string.stats_loading))
                else -> StatisticsValues(
                    remember(snapshot, interval) {
                        val scale = interval ?: snapshot.interval
                        if (scale == snapshot.interval) snapshot else snapshot.copy(interval = scale)
                    },
                    period, metric, selection, visible, first,
                    resize = { visible = it },
                    scroll = { first = it },
                    onInterval = {
                        interval = it
                        view.haptic(HapticEvent.Period)
                    },
                    goalGradient = goalGradient,
                    showLine = showAverage,
                    onLineChange = preferences::setNutrientAverage,
                    weightLine = weightLine.forInterval(interval ?: snapshot.interval, groupedLine),
                    onWeightLine = {
                        if ((interval ?: snapshot.interval) == StatisticsInterval.Day || weightLine != WeightLine.Rolling) weightLine = it
                        if (it != WeightLine.Rolling) groupedLine = it
                    },
                    select = { metric = it },
                    pick = { selection = it },
                    open = { dates ->
                        val start = dates.start
                        if (dates.endInclusive == start) {
                            onDay(DateKeys.format(start))
                        } else {
                            interval = StatisticsInterval.Day
                            when (dates) {
                                StatisticsPeriod.Month.dates(start) -> select(StatisticsSelection(StatisticsPeriod.Month, start))
                                StatisticsPeriod.Week.dates(start) -> select(StatisticsSelection(StatisticsPeriod.Week, start))
                                else -> selection = start
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PeriodSelector(
    window: StatisticsSelection,
    today: LocalDate,
    select: (StatisticsPeriod) -> Unit,
    chooseDates: () -> Unit,
    move: (Long) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        listOf(
            StatisticsPeriod.Week to R.string.stats_week,
            StatisticsPeriod.Month to R.string.stats_month,
            StatisticsPeriod.Year to R.string.stats_year,
        ).forEach { (option, label) ->
            PeriodTab(Modifier.weight(1f), label, option == window.period) { select(option) }
        }
        Box(Modifier.weight(1f)) {
            PeriodTab(Modifier.fillMaxWidth(), R.string.stats_more, !window.period.calendar) { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                StatisticsPeriod.entries.filter { it.rollingDays != null }.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.stats_last_days, requireNotNull(option.rollingDays).toInt()),
                                color = if (option == window.period) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            menu = false
                            select(option)
                        },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.stats_pick_dates)) },
                    onClick = {
                        menu = false
                        chooseDates()
                    },
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { move(-1) }, enabled = window.moved(-1, today) != null) {
            Icon(AppIcons.ChevronLeft, stringResource(R.string.stats_previous))
        }
        Text(
            window.dates.summaryDates(), Modifier.weight(1f).semantics { heading() },
            textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = { move(1) }, enabled = window.moved(1, today) != null) {
            Icon(AppIcons.ChevronRight, stringResource(R.string.stats_next))
        }
    }
}

@Composable
private fun PeriodTab(modifier: Modifier, label: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.large)
            .selectable(selected, role = Role.Tab, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun StatisticsValues(
    data: DiaryStatistics,
    period: StatisticsPeriod,
    metric: StatisticsMetric,
    selection: LocalDate,
    visible: Int,
    first: Int?,
    resize: (Int) -> Unit,
    scroll: (Int) -> Unit,
    goalGradient: Boolean,
    showLine: Boolean,
    onLineChange: (Boolean) -> Unit,
    weightLine: WeightLine,
    onWeightLine: (WeightLine) -> Unit,
    select: (StatisticsMetric) -> Unit,
    pick: (LocalDate) -> Unit,
    open: (ClosedRange<LocalDate>) -> Unit,
    onInterval: (StatisticsInterval) -> Unit,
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
    val header = when (data.interval) {
        StatisticsInterval.Day -> R.string.stats_days
        StatisticsInterval.Week -> R.string.stats_weeks
        StatisticsInterval.Month -> R.string.stats_months
    }
    val name = stringResource(metric.nutrient?.label ?: R.string.stats_mass)
    Text(stringResource(header, name, stringResource(metric.unit)), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        listOf(
            StatisticsInterval.Day to R.string.stats_day,
            StatisticsInterval.Week to R.string.stats_week,
            StatisticsInterval.Month to R.string.stats_month,
        ).forEach { (option, label) ->
            PeriodTab(Modifier.weight(1f), label, option == data.interval) {
                if (option != data.interval) onInterval(option)
            }
        }
    }
    val exactDayLabels = !period.calendar || period == StatisticsPeriod.Year
    val viewport = ChartViewport(data.points.size, visible)
    val index = data.points.indexOfFirst { selection in it.dates }.coerceAtLeast(0)
    val start = first ?: viewport.showing(viewport.lastStart, index)
    StatisticsChart(
        data, metric, exactDayLabels, index, goalGradient, showLine, onLineChange, weightLine, onWeightLine,
        viewport, start, scroll,
        resize = { count ->
            scroll(ChartViewport(data.points.size, count).showing(start, index))
            resize(count)
        },
        pick = { next ->
            scroll(viewport.showing(start, next))
            pick(data.points[next].dates.start)
        },
        open = open,
    )
    StatisticsSummary(data, metric, name, compareWeight = !period.calendar)
}

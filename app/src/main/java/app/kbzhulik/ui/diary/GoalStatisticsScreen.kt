package app.kbzhulik.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.*
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

private const val TimelineDays = 30

internal fun StatisticsSelection.timelineDates(today: LocalDate): ClosedRange<LocalDate> {
    val range = dates
    // Reserve blank slots for the rest of the first window early in a month or year.
    val end = if (period == StatisticsPeriod.Month || period == StatisticsPeriod.Year) {
        maxOf(today, range.start.plusDays(TimelineDays - 1L))
    } else today
    return range.start..minOf(end, range.endInclusive)
}

// Distribute rounding pixels so any 30 consecutive slots fill exactly one viewport.
internal fun goalSlotPixels(width: Int, days: Int, index: Int): Int {
    val visible = minOf(days, TimelineDays)
    return (index + 1) * width / visible - index * width / visible
}

private val zones = listOf(CalendarMark.Met, CalendarMark.Minor, CalendarMark.Major, CalendarMark.Unrated)

private val CalendarMark.label get() = when (this) {
    CalendarMark.Met -> R.string.goal_stats_met
    CalendarMark.Minor -> R.string.goal_stats_minor
    CalendarMark.Major -> R.string.goal_stats_major
    CalendarMark.Unrated -> R.string.goal_stats_unrated
}

@Composable
internal fun GoalStatisticsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(AppIcons.ChartColumn, stringResource(R.string.goal_stats))
    }
}

@Composable
internal fun GoalStatisticsScreen(service: DiaryService, onDay: (String) -> Unit, onBack: () -> Unit) {
    var today by remember { mutableStateOf(LocalDate.parse(DateKeys.today())) }
    var window by rememberSaveable { mutableStateOf(StatisticsSelection(StatisticsPeriod.Month, today)) }
    var metric by rememberSaveable { mutableStateOf<NutrientMetric?>(null) }
    var chooseDates by rememberSaveable { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var zone by rememberSaveable { mutableStateOf<CalendarMark?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val view = LocalView.current
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        today = LocalDate.parse(DateKeys.today())
        revision++
    }
    fun select(next: StatisticsSelection) {
        if (next != window) {
            window = next
            selected = null
            zone = null
            view.haptic(HapticEvent.Period)
        }
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (chooseDates && lifecycle == Lifecycle.State.RESUMED) {
        StatisticsDateRangeDialog(
            initial = window.dates, today = today, onDismiss = { chooseDates = false },
            onSelected = {
                select(StatisticsSelection(StatisticsPeriod.Custom, it.endInclusive, it.start))
                chooseDates = false
            },
        )
    }

    val dates = window.dates.start..minOf(today, window.dates.endInclusive)
    var marks by remember(window, metric) { mutableStateOf<Map<String, CalendarMark>?>(null) }
    var failed by remember(window, metric) { mutableStateOf(false) }
    LaunchedEffect(window, metric, today, revision) {
        failed = false
        try {
            marks = service.goalMarks(dates, DateKeys.format(today), metric)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val scroll = key(window) { rememberLazyListState() }
    val data = marks
    FlowScreen(stringResource(R.string.goal_stats), onBack) {
        PeriodSelector(window, today, select = { select(window.choose(it, today)) },
            chooseDates = { chooseDates = true }, move = { window.moved(it, today)?.let(::select) })
        AppCard {
            StatisticsTabs(listOf(null) + NutrientMetric.entries, metric, { metric = it }) {
                when (it) {
                    null -> R.string.filter_all
                    NutrientMetric.Calories -> R.string.goal_stats_k
                    NutrientMetric.Protein -> R.string.goal_stats_b
                    NutrientMetric.Fat -> R.string.goal_stats_f
                    NutrientMetric.Carbs -> R.string.goal_stats_c
                }
            }
            when {
                failed -> ErrorWithRetry(R.string.stats_error) { revision++ }
                data == null -> CenteredMessage(stringResource(R.string.stats_loading))
                data.isEmpty() -> CenteredMessage(stringResource(R.string.goal_stats_empty))
                else -> GoalTimeline(window.timelineDates(today), data, scroll, selected, { selected = it }, onDay)
            }
        }
        if (!failed && !data.isNullOrEmpty()) {
            val groups = remember(data) { data.keys.sortedDescending().groupBy { data.getValue(it) } }
            GoalDistribution(groups, data.size) { zone = it }
            if (lifecycle == Lifecycle.State.RESUMED) zone?.let { mark ->
                GoalDates(mark, groups[mark].orEmpty(), onDay, onDismiss = { zone = null })
            }
        }
    }
}

@Composable
private fun GoalTimeline(
    dates: ClosedRange<LocalDate>,
    marks: Map<String, CalendarMark>,
    scroll: LazyListState,
    selected: String?,
    select: (String) -> Unit,
    onDay: (String) -> Unit,
) {
    val dark = LocalKbzhulikDarkTheme.current
    val style = MaterialTheme.typography.labelMedium
    val height = 44.dp
    Column(Modifier.padding(vertical = AppSpacing.related)) {
        Row {
            Column {
                zones.forEach { mark ->
                    Box(Modifier.width(74.dp).height(height).background(mark.style(dark).second.copy(alpha = .14f)),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(mark.label), style = style, textAlign = TextAlign.Center)
                    }
                }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val dayCount = dates.calendarDays().toInt().coerceAtLeast(1)
                val density = LocalDensity.current
                val width = constraints.maxWidth
                val slot = with(density) { goalSlotPixels(width, dayCount, 0).toDp() }
                val labelWidth = with(density) { (style.fontSize * 3.5f).toDp() }
                val spacing = (1..minOf(dayCount, TimelineDays) step 2).firstOrNull {
                    slot * it >= labelWidth
                } ?: dayCount
                val dot = minOf(9.dp, slot * .72f)
                LazyRow(state = scroll, reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
                    items(dayCount) { offset ->
                        val dayWidth = with(density) { goalSlotPixels(width, dayCount, offset).toDp() }
                        val date = dates.endInclusive.minusDays(offset.toLong())
                        val key = DateKeys.format(date)
                        val mark = marks[key]
                        val action = if (mark == null) Modifier else {
                            val label = stringResource(R.string.goal_stats_details, DateKeys.formatLong(key),
                                stringResource(mark.style(dark).first))
                            Modifier.clickable { select(key) }.semantics { contentDescription = label }
                        }
                        Column(Modifier.width(dayWidth).then(action), horizontalAlignment = Alignment.CenterHorizontally) {
                            zones.forEach { band ->
                                val color = band.style(dark).second
                                Box(Modifier.fillMaxWidth().height(height)
                                    .background(color.copy(alpha = if (key == selected) .24f else .09f)),
                                    contentAlignment = Alignment.Center) {
                                    if (band == mark) {
                                        Spacer(Modifier.size(if (key == selected) minOf(14.dp, dayWidth) else dot).background(color, CircleShape))
                                    }
                                }
                            }
                            if (offset % spacing == spacing / 2) {
                                Text(date.format(statisticsDate).take(5),
                                    Modifier.requiredWidth(slot * spacing).padding(top = 6.dp),
                                    style = style, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        selected?.let { date ->
            marks[date]?.let { mark ->
                TextButton(onClick = { onDay(date) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.goal_stats_details, DateKeys.formatLong(date),
                        stringResource(mark.style(dark).first)), Modifier.weight(1f))
                    Icon(AppIcons.ChevronRight, stringResource(R.string.stats_open_day))
                }
            }
        }
    }
}

@Composable
private fun GoalDistribution(groups: Map<CalendarMark, List<String>>, total: Int, onZone: (CalendarMark) -> Unit) {
    val max = groups.values.maxOf { it.size }
    AppCard {
        Text(stringResource(R.string.goal_stats_distribution), Modifier.padding(AppSpacing.cardPadding),
            style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.related, vertical = AppSpacing.related)) {
            zones.forEach { mark ->
                val count = groups[mark].orEmpty().size
                val (description, color) = mark.style(LocalKbzhulikDarkTheme.current)
                val label = stringResource(description)
                Column(Modifier.weight(1f).clickable(enabled = count > 0) { onZone(mark) }
                    .semantics { contentDescription = label }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(count.toString(), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.stats_macro_percent, Format.macro(count * 100.0 / total)),
                        style = MaterialTheme.typography.labelMedium)
                    Box(Modifier.height(112.dp).padding(vertical = 6.dp), contentAlignment = Alignment.BottomCenter) {
                        Spacer(Modifier.width(32.dp).fillMaxHeight(count.toFloat() / max)
                            .background(color, MaterialTheme.shapes.extraSmall))
                    }
                    Text(stringResource(mark.label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun GoalDates(mark: CalendarMark, days: List<String>, onDay: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(mark.style(LocalKbzhulikDarkTheme.current).first)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(days, key = { it }) { day ->
                    Text(DateKeys.formatLong(day), Modifier.fillMaxWidth().clickable { onDay(day) }.padding(vertical = 14.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) } },
    )
}

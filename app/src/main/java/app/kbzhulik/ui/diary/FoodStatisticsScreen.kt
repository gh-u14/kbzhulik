package app.kbzhulik.ui.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.*
import app.kbzhulik.ui.theme.AppSpacing
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoodStatisticsScreen(
    kind: FoodKind,
    id: String,
    service: DiaryService,
    onDay: (String) -> Unit,
    onBack: () -> Unit,
) {
    var today by remember { mutableStateOf(LocalDate.parse(DateKeys.today())) }
    var window by rememberSaveable { mutableStateOf(StatisticsSelection(StatisticsPeriod.Month, today)) }
    var includeRecipes by rememberSaveable { mutableStateOf(false) }
    var metric by rememberSaveable { mutableStateOf<StatisticsMetric?>(null) }
    var chooseDates by rememberSaveable { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    val view = LocalView.current
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        today = LocalDate.parse(DateKeys.today())
        revision++
    }
    fun select(next: StatisticsSelection) {
        if (next != window) {
            window = next
            view.haptic(HapticEvent.Period)
        }
    }
    if (chooseDates) {
        StatisticsDateRangeDialog(
            initial = window.dates, today = today, onDismiss = { chooseDates = false },
            onSelected = {
                select(StatisticsSelection(StatisticsPeriod.Custom, it.endInclusive, it.start))
                chooseDates = false
            },
        )
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title.ifEmpty { stringResource(R.string.diary_statistics) }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(AppIcons.ArrowLeft, stringResource(R.string.back)) }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        key(kind, id, window) {
            var data by remember { mutableStateOf<FoodStatisticsModes?>(null) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(today, revision) {
                failed = false
                try {
                    val result = service.loadFoodStatistics(kind, id, window, DateKeys.format(today))
                    title = result.direct.name
                    data = result
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
            val snapshot = if (includeRecipes) data?.includingRecipes else data?.direct
            val list = rememberLazyListState()
            if (snapshot == null && !failed) {
                CenteredMessage(stringResource(R.string.stats_loading))
            } else LazyColumn(
                state = list,
                contentPadding = PaddingValues(horizontal = AppSpacing.screen, vertical = AppSpacing.group),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                        PeriodSelector(
                            window, today, select = { select(window.choose(it, today)) },
                            chooseDates = { chooseDates = true },
                            move = { window.moved(it, today)?.let(::select) },
                        )
                        if (kind == FoodKind.Product) {
                            AppCard {
                                StatisticsTabs(listOf(false, true), includeRecipes, { includeRecipes = it }) {
                                    if (it) R.string.food_stats_recipes else R.string.food_stats_direct
                                }
                            }
                        }
                        when {
                            failed || snapshot == null -> ErrorWithRetry(R.string.stats_error) { revision++ }
                            snapshot.history.isEmpty() -> CenteredMessage(stringResource(R.string.stats_no_value))
                            else -> {
                                FoodSummaryCard(snapshot)
                                NutrientTotals(snapshot.nutrients)
                                FoodChart(snapshot, metric, { metric = it }, onDay)
                                Text(stringResource(R.string.food_stats_history), Modifier.padding(top = AppSpacing.group), style = MaterialTheme.typography.titleMedium)
                                HistoryRow(stringResource(R.string.food_stats_date), stringResource(R.string.food_stats_count), stringResource(R.string.ingredient_grams))
                                HorizontalDivider()
                            }
                        }
                    }
                }
                if (snapshot != null && !failed) {
                    items(snapshot.history, key = { DateKeys.format(it.date) }) { day ->
                        HistoryRow(
                            day.date.format(statisticsDate), day.portions.toString(), Format.macro(day.grams),
                            Modifier.clickable { onDay(DateKeys.format(day.date)) }.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodSummaryCard(data: FoodStatistics) {
    AppCard {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
            SummaryRow(stringResource(R.string.food_stats_days), stringResource(R.string.food_stats_ratio, data.history.size, data.dayCount))
            SummaryRow(stringResource(R.string.food_stats_count), data.portions.toString())
            SummaryRow(stringResource(R.string.food_stats_total), stringResource(R.string.grams_value, Format.macro(data.grams)))
            SummaryRow(stringResource(R.string.food_stats_average), stringResource(R.string.grams_value, Format.macro(requireNotNull(data.average))))
            SummaryRow(stringResource(R.string.food_stats_last), data.history.first().date.format(statisticsDate))
        }
    }
}

@Composable
private fun HistoryRow(date: String, count: String, mass: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(date, Modifier.weight(1.3f), style = MaterialTheme.typography.bodyMedium)
        Text(count, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        Text(mass, Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun FoodStatistics.dailyBars(metric: NutrientMetric?): List<ChartBar> =
    List(dayCount) { index ->
        val date = start.plusDays(index.toLong())
        val amount = days[date]?.let { day -> metric?.valueIn(day.nutrients) ?: day.grams }
        ChartBar(date, amount, goal = null, mixed = false)
    }

@Composable
internal fun FoodChart(
    data: FoodStatistics,
    metric: StatisticsMetric?,
    select: (StatisticsMetric?) -> Unit,
    onDay: (String) -> Unit,
) {
    val bars = remember(data, metric) { data.dailyBars(metric?.nutrient) }
    var visible by rememberSaveable { mutableIntStateOf(30) }
    var selected by rememberSaveable { mutableIntStateOf(bars.indexOfLast { it.value != null }) }
    var offset by rememberSaveable { mutableStateOf<Int?>(null) }
    val viewport = ChartViewport(bars.size, visible)
    val index = selected.coerceIn(bars.indices)
    val first = offset?.coerceIn(0, viewport.lastStart) ?: viewport.showing(viewport.lastStart, index)
    val bar = bars[index]
    fun pick(next: Int) {
        selected = next
        offset = viewport.showing(first, next)
    }
    AppCard {
        val options = listOf(null) + StatisticsMetric.entries.filter { it.nutrient != null }
        StatisticsTabs(options, metric, select) { it?.label ?: R.string.diary_body_mass }
        Column(Modifier.padding(AppSpacing.cardPadding)) {
            ChartRangeControl(viewport, first, resize = { count ->
                offset = ChartViewport(bars.size, count).showing(first, index)
                visible = count
            }) { bars[it].date..bars[it].date }
            Spacer(Modifier.height(AppSpacing.group))
            Plot(
                bars, metric, index, StatisticsInterval.Day,
                exactDayLabels = bars.first().date.month != bars.last().date.month || bars.size > 31,
                trend = null, average = null, goalGradient = false,
                viewport = viewport, first = first, scroll = { offset = it }, pick = ::pick,
            )
            if (bars.any { it.value == 0.0 }) {
                Text(stringResource(R.string.stats_zero_hint), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = index > 0, onClick = { pick(index - 1) }) {
                    Icon(AppIcons.ChevronLeft, stringResource(R.string.stats_prev_point))
                }
                val date = DateKeys.format(bar.date)
                Column(
                    Modifier.weight(1f).clickable(onClickLabel = stringResource(R.string.stats_open_day)) {
                        onDay(date)
                    }.padding(vertical = AppSpacing.group),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        DateKeys.formatLong(date), color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                    val value = bar.value?.let {
                        stringResource(R.string.stats_value, metric?.format(it) ?: Format.macro(it),
                            stringResource(metric?.unit ?: R.string.goals_g))
                    } ?: stringResource(R.string.stats_no_value)
                    Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
                IconButton(enabled = index < bars.lastIndex, onClick = { pick(index + 1) }) {
                    Icon(AppIcons.ChevronRight, stringResource(R.string.stats_next_point))
                }
            }
        }
    }
}

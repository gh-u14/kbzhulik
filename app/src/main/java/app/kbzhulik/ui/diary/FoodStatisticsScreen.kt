package app.kbzhulik.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import java.time.format.DateTimeFormatter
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
    var metric by rememberSaveable { mutableStateOf<NutrientMetric?>(null) }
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
        key(window, includeRecipes) {
            var data by remember { mutableStateOf<FoodStatistics?>(null) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(today, revision) {
                failed = false
                try {
                    val result = service.loadFoodStatistics(kind, id, window, includeRecipes, DateKeys.format(today))
                    title = result.name
                    data = result
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
            val snapshot = data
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
                                FoodChart(snapshot, metric) { metric = it }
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

private val shortDate = DateTimeFormatter.ofPattern("dd.MM")

@Composable
private fun FoodChart(data: FoodStatistics, metric: NutrientMetric?, select: (NutrientMetric?) -> Unit) {
    fun value(day: FoodDay) = metric?.valueIn(day.nutrients) ?: day.grams
    val maximum = remember(data, metric) { data.history.maxOf(::value) }
    val unit = stringResource(if (metric == NutrientMetric.Calories) R.string.total_kcal else R.string.goals_g)
    AppCard {
        StatisticsTabs(listOf(null) + NutrientMetric.entries, metric, select) { option ->
            when (option) {
                null -> R.string.diary_body_mass
                NutrientMetric.Calories -> R.string.total_kcal
                NutrientMetric.Protein -> R.string.total_protein
                NutrientMetric.Fat -> R.string.total_fat
                NutrientMetric.Carbs -> R.string.total_carbs
            }
        }
        LazyRow(
            reverseLayout = true,
            contentPadding = PaddingValues(AppSpacing.group),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.related, Alignment.CenterHorizontally),
        ) {
            items(data.dayCount) { index ->
                val date = data.start.plusDays((data.dayCount - index - 1).toLong())
                val amount = data.days[date]?.let(::value)
                val label = amount?.let { if (metric == NutrientMetric.Calories) Format.kcal(it) else Format.macro(it) }
                val description = date.format(statisticsDate) + ", " + (label?.let { "$it $unit" } ?: stringResource(R.string.stats_no_value))
                Column(
                    Modifier.widthIn(min = 46.dp).clearAndSetSemantics { contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.height(136.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (amount != null) {
                            Text("$label $unit", style = MaterialTheme.typography.labelSmall)
                            val fraction = if (maximum > 0) (amount / maximum).toFloat() else 0f
                            Spacer(Modifier.size(if (amount == 0.0) 4.dp else 22.dp, maxOf(4.dp, 104.dp * fraction))
                                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                        }
                    }
                    Text(date.format(shortDate), Modifier.padding(top = AppSpacing.related), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

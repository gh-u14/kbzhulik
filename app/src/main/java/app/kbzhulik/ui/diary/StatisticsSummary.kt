package app.kbzhulik.ui.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.kbzhulik.R
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.AccentSlot
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import app.kbzhulik.ui.theme.NutrientAccent
import java.time.LocalDate
import kotlin.math.abs

internal fun ClosedRange<LocalDate>.summaryDates(): String {
    val first = start.format(statisticsDate)
    return if (start == endInclusive) first else "$first – ${endInclusive.format(statisticsDate)}"
}

internal fun StatisticsMetric.signedChange(change: Double): String {
    val magnitude = format(abs(change))
    return when {
        magnitude == format(0.0) -> magnitude
        change < 0 -> "−$magnitude"
        else -> "+$magnitude"
    }
}

@Composable
internal fun StatisticsSummary(data: DiaryStatistics, metric: StatisticsMetric, name: String, compareWeight: Boolean) {
    val dates = data.included ?: return
    val unit = stringResource(metric.unit)
    val missing = stringResource(R.string.value_unavailable)
    @Composable
    fun value(number: Double?, signed: Boolean = false): String {
        if (number == null) return missing
        val text = if (signed) metric.signedChange(number) else metric.format(number)
        return stringResource(R.string.stats_value, text, unit)
    }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            Text(
                stringResource(R.string.stats_summary, name), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(dates.summaryDates(), style = MaterialTheme.typography.bodyMedium)
            val nutrient = metric.nutrient
            if (nutrient == null) {
                val weight = data.weight
                SummaryRow(stringResource(R.string.stats_weight_mean), value(weight.average))
                SummaryRow(stringResource(R.string.stats_count), weight.count.toString())
                weight.first?.let {
                    val label = if (weight.count == 1) R.string.stats_single else R.string.stats_first
                    SummaryRow(stringResource(label, LocalDate.parse(it.date).format(statisticsDate)), value(it.kg))
                }
                weight.change?.let { change ->
                    val last = requireNotNull(weight.last)
                    SummaryRow(stringResource(R.string.stats_last, LocalDate.parse(last.date).format(statisticsDate)), value(last.kg))
                    SummaryRow(stringResource(R.string.stats_weight_change), value(change, signed = true))
                }
                if (compareWeight) {
                    HorizontalDivider()
                    data.previous?.let {
                        SummaryRow(stringResource(R.string.stats_previous_mean, it.summaryDates()), value(weight.previousAverage))
                    }
                    SummaryRow(stringResource(R.string.stats_delta), value(weight.averageChange, signed = true))
                }
            } else {
                val stats = data.nutrients.getValue(nutrient)
                SummaryRow(stringResource(R.string.stats_mean), value(stats.average))
                SummaryRow(stringResource(R.string.stats_min), value(stats.minimum))
                SummaryRow(stringResource(R.string.stats_max), value(stats.maximum))
                SummaryRow(stringResource(R.string.stats_food_count), data.foodDays.toString())
                HorizontalDivider()
                data.previous?.let {
                    SummaryRow(stringResource(R.string.stats_previous_mean, it.summaryDates()), value(stats.previousAverage))
                }
                SummaryRow(stringResource(R.string.stats_delta), value(stats.change, signed = true))
                HorizontalDivider()
                val goals = stats.goals
                val rate = goals.fraction?.let {
                    stringResource(R.string.stats_rate, goals.met, goals.eligible, Format.macro(it * 100).removeSuffix(",0"))
                } ?: stringResource(R.string.stats_no_eligible)
                SummaryRow(stringResource(R.string.stats_goal_rate), rate)
                data.today?.let { today ->
                    val actual = today.nutrients?.let(nutrient::valueIn)
                    SummaryRow(
                        stringResource(R.string.stats_today, goalCaption(today.goals[nutrient], unit)),
                        if (actual == null) stringResource(R.string.stats_no_value) else value(actual),
                    )
                }
            }
        }
    }
    val nutrient = metric.nutrient ?: return
    val stats = data.nutrients.getValue(nutrient)
    if (nutrient == NutrientMetric.Calories) {
        CalorieCharts(data.calorieSplit, data.macroShares, stats.average?.let(metric::format) ?: missing, data.calorieGoalFraction)
    }
    SourceRanking(stringResource(R.string.stats_sources, name), stats.sources, metric, dates)
    if (nutrient == NutrientMetric.Calories && data.frequentFoods.isNotEmpty()) {
        FrequencyRanking(data.frequentFoods, data.frequentProducts, dates)
    }
}

private enum class FrequencyMode(val label: Int, val hint: Int) {
    Diary(R.string.stats_frequency_diary, R.string.stats_frequency_hint),
    Products(R.string.stats_frequency_products, R.string.stats_frequency_products_hint),
}

@Composable
internal fun FrequencyRanking(
    foods: List<FoodFrequency>,
    products: List<FoodFrequency>,
    dates: ClosedRange<LocalDate>,
) {
    var mode by rememberSaveable { mutableStateOf(FrequencyMode.Diary) }
    val items = if (mode == FrequencyMode.Diary) foods else products
    FoodRanking(
        stringResource(R.string.stats_frequent_foods), items, StatisticsMetric.Calories, dates,
        description = stringResource(mode.hint, dates.summaryDates()),
        emptyMessage = R.string.stats_frequency_empty,
        tabs = { StatisticsTabs(FrequencyMode.entries, mode, { mode = it }) { it.label } },
    ) { visible ->
        val calendarDays = visible.first().calendarDays
        RankingTable(
            rows = visible.map { food ->
                RankingRow(food.name, food.days.toString(), rankingPercent(food.fraction))
            },
            amountAlign = TextAlign.Center,
            amountHeader = pluralStringResource(R.plurals.stats_frequency_days, calendarDays, calendarDays),
        )
    }
}

private fun rankingPercent(fraction: Double) = Format.macro(fraction * 100).removeSuffix(",0")

private data class MacroSlice(val metric: NutrientMetric, val fraction: Double, val color: Color, val icon: ImageVector)

@Composable
internal fun CalorieCharts(split: CalorieSplit?, shares: MacroShares?, average: String, goalFraction: Float?) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            MacroChart(shares, average, goalFraction)
            HorizontalDivider(Modifier.padding(vertical = AppSpacing.group))
            Text(stringResource(R.string.stats_entry_types), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (split == null) {
                Text(stringResource(R.string.stats_calories_empty), style = MaterialTheme.typography.bodyMedium)
            } else {
                EntryTypeChart(split)
            }
        }
    }
}

@Composable
private fun EntryTypeChart(split: CalorieSplit) {
    val dictionary = MaterialTheme.colorScheme.primary
    val manual = MaterialTheme.colorScheme.outline
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
        Box(Modifier.widthIn(max = 324.dp).fillMaxWidth(0.38f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            ShareRing(listOf(split.dictionaryFraction to dictionary, split.manualFraction to manual))
            Text(stringResource(R.string.ingredient_calories, Format.kcal(split.total)), Modifier.fillMaxWidth(0.65f),
                textAlign = TextAlign.Center, maxLines = 1, style = MaterialTheme.typography.titleMedium,
                autoSize = TextAutoSize.StepBased(6.sp, 16.sp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            EntryTypeLegend(stringResource(R.string.dictionary_title), dictionary, split.dictionary, split.dictionaryFraction)
            EntryTypeLegend(stringResource(R.string.stats_manual), manual, split.manual, split.manualFraction)
        }
    }
}

@Composable
private fun EntryTypeLegend(label: String, color: Color, amount: Double, fraction: Double) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.related), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CapsuleShape))
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.stats_entry_amount, Format.kcal(amount), rankingPercent(fraction)),
                style = MaterialTheme.typography.titleSmall, maxLines = 1,
                autoSize = TextAutoSize.StepBased(6.sp, 14.sp))
        }
    }
}

@Composable
private fun MacroChart(shares: MacroShares?, average: String, goalFraction: Float?) {
    Text(stringResource(R.string.stats_macros), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    if (shares == null) {
        Text(stringResource(R.string.stats_macros_empty), style = MaterialTheme.typography.bodyMedium)
        return
    }
    val slices = listOf(
        MacroSlice(NutrientMetric.Protein, shares.protein, NutrientAccent.Protein.color(), AppIcons.Protein),
        MacroSlice(NutrientMetric.Fat, shares.fat, NutrientAccent.Fat.color(), AppIcons.Fat),
        MacroSlice(NutrientMetric.Carbs, shares.carbs, NutrientAccent.Carbs.color(), AppIcons.Carbs),
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
        MacroRing(slices, average, goalFraction, Modifier.widthIn(max = 324.dp).fillMaxWidth(0.38f))
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            for (slice in slices) MacroLegendRow(slice)
        }
    }
}

@Composable
private fun ShareRing(slices: List<Pair<Double, Color>>) {
    Canvas(Modifier.fillMaxSize().padding(6.dp)) {
        val stroke = Stroke(12.dp.toPx())
        val separated = slices.count { it.first > 0 } > 1
        var start = -90f
        for ((fraction, color) in slices) {
            val sweep = (fraction * 360).toFloat()
            val gap = if (separated) minOf(4f, sweep / 3) else 0f
            if (sweep > 0f) drawArc(color, start + gap / 2, sweep - gap, false, style = stroke)
            start += sweep
        }
    }
}

@Composable
private fun MacroRing(slices: List<MacroSlice>, average: String, goalFraction: Float?, modifier: Modifier) {
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        ShareRing(slices.map { it.fraction to it.color })
        Column(Modifier.fillMaxWidth(0.6f).aspectRatio(1.3f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(average, Modifier.weight(1.3f, fill = false), maxLines = 1,
                style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.1.em),
                autoSize = TextAutoSize.StepBased(6.sp, 22.sp))
            AccentSlot(visible = true, color = NutrientAccent.Calories.color(), fraction = goalFraction, middle = true)
            Text(stringResource(R.string.total_kcal), Modifier.weight(1f, fill = false), maxLines = 1,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 1.1.em),
                autoSize = TextAutoSize.StepBased(6.sp, 12.sp))
        }
    }
}

@Composable
private fun MacroLegendRow(slice: MacroSlice) {
    val (metric, fraction, color, icon) = slice
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Text(stringResource(metric.label), Modifier.weight(0.6f), maxLines = 1,
            style = MaterialTheme.typography.bodyMedium,
            autoSize = TextAutoSize.StepBased(6.sp, 14.sp))
        val percent = Format.macro(fraction * 100).removeSuffix(",0")
        Text(stringResource(R.string.stats_macro_percent, percent), Modifier.weight(0.4f),
            maxLines = 1, textAlign = TextAlign.End,
            style = MaterialTheme.typography.titleSmall,
            autoSize = TextAutoSize.StepBased(6.sp, 14.sp))
    }
}

internal enum class SourceScale(val label: Int) {
    Absolute(R.string.stats_sources_absolute),
    Relative(R.string.stats_sources_relative);

    fun fill(source: NutrientSource, maximum: Double): Float = when (this) {
        Absolute -> source.fraction
        Relative -> if (maximum > 0) source.amount / maximum else 0.0
    }.toFloat().coerceIn(0f, 1f)
}

@Composable
internal fun SourceRanking(
    title: String,
    sources: List<NutrientSource>,
    metric: StatisticsMetric,
    dates: ClosedRange<LocalDate>,
) {
    val accent = requireNotNull(metric.accent).color()
    val unit = stringResource(metric.unit)
    var scale by rememberSaveable { mutableStateOf(SourceScale.Absolute) }
    FoodRanking(title, sources, metric, dates, tabs = {
        if (sources.isNotEmpty()) StatisticsTabs(SourceScale.entries, scale, { scale = it }) { it.label }
    }) { visible ->
        // Sources are sorted by descending amount before the preview is taken.
        val maximum = sources.first().amount
        val rows = visible.map { source ->
            RankingRow(
                source.name,
                metric.format(source.amount),
                rankingPercent(source.fraction),
            )
        }
        RankingTable(rows, amountHeader = unit) { index ->
            Box(Modifier.fillMaxWidth().height(AppSpacing.related).clip(CapsuleShape).background(accent.copy(alpha = 0.12f))) {
                Spacer(Modifier.fillMaxHeight().fillMaxWidth(scale.fill(visible[index], maximum)).background(accent, CapsuleShape))
            }
        }
    }
}

private data class RankingRow(val name: String, val amount: String, val percent: String)

@Composable
private fun RankingTable(
    rows: List<RankingRow>,
    amountHeader: String,
    amountAlign: TextAlign = TextAlign.End,
    indicator: @Composable (Int) -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.bodyMedium
    val valueColor = if (LocalKbzhulikDarkTheme.current) Color.White else MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val header = RankingRow(stringResource(R.string.food_name), amountHeader, stringResource(R.string.stats_percent_header))
    val longestAmount = rows.maxBy { it.amount.length }.amount
    val longestPercent = rows.maxBy { it.percent.length }.percent
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Reserve at least a third for names. Scale all three columns together when space is tight.
        val budget = (constraints.maxWidth - 2 * with(density) { AppSpacing.group.roundToPx() }) * 2 / 3
        var style = base.copy(fontFeatureSettings = "tnum")
        fun width(text: String) = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
        fun amountWidthPx() = maxOf(width(longestAmount), width(header.amount))
        fun percentWidthPx() = maxOf(width(longestPercent), width(header.percent))
        var amount = amountWidthPx()
        var percent = percentWidthPx()
        while (amount + percent > budget && style.fontSize > 6.sp) {
            style = style.copy(fontSize = (style.fontSize.value - 0.5f).sp, lineHeight = 1.4.em)
            amount = amountWidthPx()
            percent = percentWidthPx()
        }
        val amountWidth = with(density) { amount.toDp() }
        val percentWidth = with(density) { percent.toDp() }
        @Composable
        fun TableRow(item: RankingRow, isHeader: Boolean = false) {
            val numberColor = if (isHeader) MaterialTheme.colorScheme.onSurfaceVariant else valueColor
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { if (isHeader) heading() },
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                Text(item.name, Modifier.weight(1f).alignByBaseline(), style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item.amount, Modifier.width(amountWidth).alignByBaseline(), style = style,
                    color = numberColor, textAlign = amountAlign, maxLines = 1)
                Text(item.percent, Modifier.width(percentWidth).alignByBaseline(), style = style,
                    color = numberColor, textAlign = TextAlign.End, maxLines = 1)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
                TableRow(header, isHeader = true)
                HorizontalDivider()
            }
            rows.forEachIndexed { index, item ->
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
                    TableRow(item)
                    indicator(index)
                }
            }
        }
    }
}

private const val FoodPreviewCount = 5

@Composable
private fun <T> FoodRanking(
    title: String,
    items: List<T>,
    metric: StatisticsMetric,
    dates: ClosedRange<LocalDate>,
    description: String? = null,
    emptyMessage: Int = R.string.stats_sources_zero,
    tabs: @Composable () -> Unit = {},
    rows: @Composable (List<T>) -> Unit,
) {
    var expanded by rememberSaveable(metric, dates) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth()) {
        tabs()
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (items.isEmpty()) {
                Text(stringResource(emptyMessage), style = MaterialTheme.typography.bodyMedium)
            } else rows(if (expanded) items else items.take(FoodPreviewCount))
            if (items.size > FoodPreviewCount) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (expanded) stringResource(R.string.stats_sources_less)
                        else stringResource(R.string.stats_sources_all, items.size))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SummaryRow(label: String, value: String) {
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, Modifier.padding(end = AppSpacing.group), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

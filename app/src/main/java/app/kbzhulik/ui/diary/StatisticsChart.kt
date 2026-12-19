package app.kbzhulik.ui.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun StatisticsMetric.axisLabel(value: Double) =
    if (this == StatisticsMetric.Weight) Format.macro(value) else Format.kcal(value)

internal data class ChartScale(val center: Double, val halfSpan: Double) {
    val ticks = listOf(center + halfSpan, center, center - halfSpan)
    fun fraction(value: Double) = 0.5 + (value - center) / (2 * halfSpan)
}

internal data class ChartBar(
    val date: LocalDate,
    val value: Double?,
    val goal: GoalCondition?,
    val mixed: Boolean,
)

internal fun chartIndex(x: Float, width: Int, count: Int) =
    (x / width.coerceAtLeast(1) * count).toInt().coerceIn(0, count - 1)

@Composable
internal fun StatisticsChart(
    data: DiaryStatistics,
    metric: StatisticsMetric,
    exactDayLabels: Boolean,
    selection: LocalDate,
    goalGradient: Boolean,
    showLine: Boolean,
    onLineChange: (Boolean) -> Unit,
    pick: (LocalDate) -> Unit,
    open: (ClosedRange<LocalDate>) -> Unit,
) {
    val bars = remember(data, metric) { data.bars(metric) }
    val trend = remember(metric, bars) {
        if (metric == StatisticsMetric.Weight) bars.weightTrend() else null
    }
    val index = data.points.indexOfFirst { selection in it.dates }.coerceAtLeast(0)
    val bar = bars[index]
    val unit = stringResource(metric.unit)
    val dates = data.points[index].dates
    val singleDay = dates.start == dates.endInclusive
    val action = stringResource(if (singleDay) R.string.stats_open_day else R.string.stats_open_interval)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding)) {
            val weight = metric == StatisticsMetric.Weight
            val average = if (showLine && !weight) metric.average(data) else null
            Row(
                Modifier.fillMaxWidth().toggleable(showLine, role = Role.Switch, onValueChange = onLineChange)
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (weight) R.string.stats_trend else R.string.stats_average),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                )
                if (average != null) {
                    Text(
                        stringResource(R.string.stats_value, metric.format(average), unit),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium,
                    )
                }
                Switch(checked = showLine, onCheckedChange = null)
            }
            if (weight && showLine && trend == null) {
                Text(
                    stringResource(R.string.stats_trend_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(AppSpacing.group))
            Plot(bars, metric, index, data.interval, exactDayLabels, if (showLine) trend else null, average, goalGradient) { pick(bars[it].date) }
            if (metric.nutrient != null && bars.any { it.value == 0.0 }) {
                Text(
                    stringResource(R.string.stats_zero_hint), Modifier.padding(top = AppSpacing.group),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = index > 0, onClick = { pick(bars[index - 1].date) }) {
                    Icon(AppIcons.ChevronLeft, stringResource(R.string.stats_prev_point))
                }
                Column(
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }.clickable(
                        enabled = bar.date.year in 0..9999, role = Role.Button, onClickLabel = action,
                    ) { open(dates) }.padding(vertical = AppSpacing.group),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        when {
                            singleDay -> DateKeys.formatLong(bar.date.toString())
                            dates == StatisticsPeriod.Month.dates(bar.date) -> bar.date.monthCaption()
                            else -> dates.summaryDates()
                        },
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                    Text(
                        bar.value?.let { stringResource(R.string.stats_value, metric.format(it), unit) }
                            ?: stringResource(R.string.stats_no_value),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    if (metric.nutrient != null) Text(
                        goalCaption(bar, unit), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                }
                IconButton(enabled = index < bars.lastIndex, onClick = { pick(bars[index + 1].date) }) {
                    Icon(AppIcons.ChevronRight, stringResource(R.string.stats_next_point))
                }
            }
        }
    }
}

@Composable
private fun Plot(
    bars: List<ChartBar>,
    metric: StatisticsMetric,
    selected: Int,
    interval: StatisticsInterval,
    exactDayLabels: Boolean,
    trend: WeightTrend?,
    average: Double?,
    goalGradient: Boolean,
    pick: (Int) -> Unit,
) {
    val accent = metric.accent?.color() ?: MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelSmall.copy(color = ink)
    val measurer = rememberTextMeasurer()
    val labels = remember(bars, interval, exactDayLabels, style, measurer) {
        val dayMonth = DateTimeFormatter.ofPattern("dd.MM")
        bars.map {
            val label = when {
                interval == StatisticsInterval.Month -> it.date.monthValue.toString()
                exactDayLabels || interval == StatisticsInterval.Week -> it.date.format(dayMonth)
                else -> it.date.dayOfMonth.toString()
            }
            measurer.measure(label, style)
        }
    }
    val lineColor = MaterialTheme.colorScheme.error
    val scale = remember(metric, bars, trend, goalGradient) {
        if (metric == StatisticsMetric.Weight) bars.weightScale(trend) else bars.nutrientScale(goalGradient)
    }
    scale ?: return
    val ticks = remember(scale, metric, measurer, style) {
        scale.ticks.map { measurer.measure(metric.axisLabel(it), style) }
    }
    val gutter = with(LocalDensity.current) {
        ticks.maxOf { it.size.width }.toDp() + 6.dp
    }
    val onPick by rememberUpdatedState(pick)
    Canvas(
        Modifier.fillMaxWidth().height(192.dp).padding(start = gutter).pointerInput(bars.size) {
            awaitEachGesture {
                var change = awaitFirstDown()
                // Захватываем жест с первого касания, до порога перелистывания периода.
                while (change.pressed) {
                    change.consume()
                    onPick(chartIndex(change.position.x, size.width, bars.size))
                    val id = change.id
                    change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
                }
            }
        },
    ) {
        val slot = size.width / bars.size
        val bottom = size.height - labels.maxOf { it.size.height } - 8.dp.toPx()
        val top = maxOf(8.dp.toPx(), ticks.first().size.height / 2f)
        ticks.forEachIndexed { i, label ->
            val y = top + (bottom - top) * i / 2f
            if (i < ticks.lastIndex) {
                drawLine(ink.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y))
            }
            drawText(label, topLeft = Offset(-label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
        }
        drawRect(accent.copy(alpha = 0.14f), Offset(selected * slot, 0f), Size(slot, bottom))
        drawLine(ink.copy(alpha = 0.28f), Offset(0f, bottom), Offset(size.width, bottom))
        if (metric.nutrient != null) {
            drawNutrients(bars, selected, slot, top, bottom, accent, ink, scale, average, lineColor, goalGradient)
        } else {
            drawWeight(bars, selected, slot, top, bottom, accent, scale, trend, lineColor)
        }
        var next = 0f
        labels.forEachIndexed { i, label ->
            val x = ((i + 0.5f) * slot - label.size.width / 2f)
                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            if (x >= next) {
                drawText(label, topLeft = Offset(x, bottom + 8.dp.toPx()))
                next = x + label.size.width + 6.dp.toPx()
            }
        }
    }
}

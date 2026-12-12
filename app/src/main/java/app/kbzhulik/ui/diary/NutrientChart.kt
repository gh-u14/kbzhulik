package app.kbzhulik.ui.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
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

internal data class ChartBar(
    val date: LocalDate,
    val value: Double?,
    val goal: GoalCondition?,
    val mixed: Boolean,
)

internal fun DiaryStatistics.bars(metric: StatisticsMetric): List<ChartBar> {
    val nutrient = requireNotNull(metric.nutrient)
    val byDate = days.associateBy { it.date }
    return points.map { point ->
        val goals = generateSequence(point.dates.start) { it.plusDays(1) }
            .takeWhile { it in point.dates }
            .map { byDate[it]?.goals?.get(nutrient)?.takeUnless { goal -> goal.mode == GoalMode.None } }
            .distinct().toList()
        ChartBar(point.dates.start, metric.value(point), goals.singleOrNull(), goals.size > 1)
    }
}

internal fun List<ChartBar>.chartCeiling() = maxOf(1.0, maxOf {
    maxOf(it.value ?: 0.0, it.goal?.upper ?: it.goal?.lower ?: 0.0)
})

internal fun chartIndex(x: Float, width: Int, count: Int) =
    (x / width.coerceAtLeast(1) * count).toInt().coerceIn(0, count - 1)

@Composable
internal fun NutrientChart(
    data: DiaryStatistics,
    metric: StatisticsMetric,
    yearly: Boolean,
    selection: LocalDate,
    pick: (LocalDate) -> Unit,
    open: (LocalDate) -> Unit,
) {
    val bars = remember(data, metric) { data.bars(metric) }
    val index = data.points.indexOfFirst { selection in it.dates }.coerceAtLeast(0)
    val bar = bars[index]
    val unit = stringResource(metric.unit)
    val action = stringResource(if (yearly) R.string.stats_open_month else R.string.stats_open_day)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding)) {
            Plot(bars, metric, index, yearly) { pick(bars[it].date) }
            if (bars.any { it.value == 0.0 }) {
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
                    ) { open(bar.date) }.padding(vertical = AppSpacing.group),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (yearly) StatisticsPeriod.Month.caption(bar.date) else DateKeys.formatLong(bar.date.toString()),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                    Text(
                        bar.value?.let { stringResource(R.string.stats_value, metric.format(it), unit) }
                            ?: stringResource(R.string.stats_no_value),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    Text(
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
private fun goalCaption(bar: ChartBar, unit: String): String {
    if (bar.mixed) return stringResource(R.string.stats_mixed_goal)
    val goal = bar.goal ?: return stringResource(R.string.goals_none)
    val mode = when (goal.mode) {
        GoalMode.Minimum -> R.string.goals_min
        GoalMode.Maximum -> R.string.goals_max
        GoalMode.Range -> R.string.goals_range
        GoalMode.None -> return stringResource(R.string.goals_none)
    }
    val bounds = listOfNotNull(goal.lower, goal.upper).joinToString("–") { Format.inputNumber(it) }
    return stringResource(R.string.stats_goal, stringResource(mode), bounds, unit)
}

@Composable
private fun Plot(
    bars: List<ChartBar>,
    metric: StatisticsMetric,
    selected: Int,
    yearly: Boolean,
    pick: (Int) -> Unit,
) {
    val accent = requireNotNull(metric.accent).color()
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelSmall.copy(color = ink)
    val measurer = rememberTextMeasurer()
    val labels = remember(bars, yearly, style, measurer) {
        bars.map { measurer.measure((if (yearly) it.date.monthValue else it.date.dayOfMonth).toString(), style) }
    }
    val ceiling = remember(bars) { bars.chartCeiling() }
    val onPick by rememberUpdatedState(pick)
    Canvas(
        Modifier.fillMaxWidth().height(192.dp).pointerInput(bars.size) {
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
        val width = minOf(slot * 0.72f, 32.dp.toPx())
        val bottom = size.height - labels.maxOf { it.size.height } - 8.dp.toPx()
        val top = 8.dp.toPx()
        fun y(value: Double) = bottom - (bottom - top) * (value / ceiling).toFloat()
        drawRect(accent.copy(alpha = 0.14f), Offset(selected * slot, 0f), Size(slot, bottom))
        drawLine(ink.copy(alpha = 0.28f), Offset(0f, bottom), Offset(size.width, bottom))
        bars.forEachIndexed { i, bar ->
            val x = (i + 0.5f) * slot
            when (bar.value) {
                null -> Unit
                0.0 -> drawCircle(accent, minOf(width / 2, 3.dp.toPx()), Offset(x, bottom))
                else -> {
                    val height = (bottom - y(bar.value)).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        if (i == selected) accent else accent.copy(alpha = 0.76f),
                        Offset(x - width / 2, bottom - height), Size(width, height),
                        CornerRadius(minOf(width / 2, 5.dp.toPx())),
                    )
                }
            }
        }
        // Непрерывные участки сохраняют одинаковый шаг пунктира на границах столбцов.
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        var start = 0
        while (start < bars.size) {
            val goal = bars[start].goal
            var end = start + 1
            while (end < bars.size && bars[end].goal == goal) end++
            if (goal != null) {
                val line = y(requireNotNull(goal.upper ?: goal.lower))
                if (goal.mode == GoalMode.Range) {
                    val height = (y(requireNotNull(goal.lower)) - line).coerceAtLeast(2.dp.toPx())
                    drawRect(ink.copy(alpha = 0.22f), Offset(start * slot, line), Size((end - start) * slot, height))
                } else {
                    drawLine(ink, Offset(start * slot, line), Offset(end * slot, line), 1.5.dp.toPx(), pathEffect = dash)
                }
            }
            start = end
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

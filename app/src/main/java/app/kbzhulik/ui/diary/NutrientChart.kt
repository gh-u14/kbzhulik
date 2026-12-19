package app.kbzhulik.ui.diary

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.domain.*
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

internal fun DiaryStatistics.bars(metric: StatisticsMetric): List<ChartBar> {
    val nutrient = metric.nutrient ?: return points.map {
        ChartBar(it.dates.start, it.weightKg, null, false)
    }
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

internal fun List<ChartBar>.nutrientScale(): ChartScale {
    val half = chartCeiling() / 2
    // Две значащие цифры шага, но не мельче единицы отображения.
    val unit = maxOf(1.0, 10.0.pow(floor(log10(half)) - 1))
    val step = ceil(half / unit) * unit
    return ChartScale(step, step)
}

@Composable
internal fun goalCaption(bar: ChartBar, unit: String): String {
    if (bar.mixed) return stringResource(R.string.stats_mixed_goal)
    return goalCaption(bar.goal, unit)
}

@Composable
internal fun goalCaption(goal: GoalCondition?, unit: String): String {
    if (goal == null) return stringResource(R.string.goals_none)
    val mode = when (goal.mode) {
        GoalMode.Minimum -> R.string.goals_min
        GoalMode.Maximum -> R.string.goals_max
        GoalMode.Range -> R.string.goals_range
        GoalMode.None -> return stringResource(R.string.goals_none)
    }
    val bounds = listOfNotNull(goal.lower, goal.upper).joinToString("–") { Format.inputNumber(it) }
    return stringResource(R.string.stats_goal, stringResource(mode), bounds, unit)
}

internal fun DrawScope.drawNutrients(
    bars: List<ChartBar>, selected: Int, slot: Float, top: Float, bottom: Float, accent: Color, ink: Color,
    scale: ChartScale, average: Double?, averageColor: Color,
) {
    val width = minOf(slot * 0.72f, 32.dp.toPx())
    fun y(value: Double) = bottom - (bottom - top) * scale.fraction(value).toFloat()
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
    if (average != null) {
        // Между длинными штрихами среднего остаётся виден пунктир совпавшей цели.
        val line = y(average)
        drawLine(
            averageColor, Offset(0f, line), Offset(size.width, line), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx())),
        )
    }
}

package app.kbzhulik.ui.diary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

internal data class WeightTrend(val firstKg: Double, val lastKg: Double)

// Линейная регрессия по позициям на оси времени. Пропуски сохраняют расстояние между точками.
internal fun List<ChartBar>.weightTrend(): WeightTrend? {
    val samples = mapIndexedNotNull { index, bar -> bar.value?.let { index to it } }
    if (samples.size < 2) return null
    val meanX = samples.map { it.first }.average()
    val meanY = samples.map { it.second }.average()
    val slope = samples.sumOf { (x, y) -> (x - meanX) * (y - meanY) } /
        samples.sumOf { (x, _) -> (x - meanX) * (x - meanX) }
    fun estimate(x: Int) = meanY + slope * (x - meanX)
    return WeightTrend(estimate(samples.first().first), estimate(samples.last().first))
}

// Индексы дневного ряда сохраняют пропуски. Шкала и отрисовка используют одни и те же отрезки.
internal inline fun List<ChartBar>.rollingSegments(draw: (Int, Int) -> Unit) {
    var previous = -1
    for (index in indices) {
        if (this[index].rollingKg == null) continue
        if (previous >= 0 && index - previous < 7) draw(previous, index)
        previous = index
    }
}

// Тренд рассчитан за весь период. Для шкалы берём только часть линии внутри окна.
internal fun List<ChartBar>.visibleWeightScale(
    viewport: ChartViewport, offset: Float, trend: WeightTrend?,
): ChartScale? {
    val range = viewport.visible(offset)
    val visible = subList(range.first, range.last + 1)
    val first = indexOfFirst { it.value != null }
    val last = indexOfLast { it.value != null }
    if (first < 0 || last < range.first || first > range.last) return null

    // В промежутке без замеров остаётся соединительный отрезок.
    val segment = if (trend == null && visible.none { it.value != null }) {
        val left = (range.first - 1 downTo first).first { this[it].value != null }
        val right = (range.last + 1..last).first { this[it].value != null }
        WeightTrend(requireNotNull(this[left].value), requireNotNull(this[right].value))
            .clipped(left, right, offset, viewport.count)
    } else {
        trend?.clipped(first, last, offset, viewport.count)
    }
    val edges = mutableListOf<Double>()
    rollingSegments { left, right ->
        if (left < range.first || right > range.last) {
            val line = WeightTrend(requireNotNull(this[left].rollingKg), requireNotNull(this[right].rollingKg))
            line.clipped(left, right, offset, viewport.count)?.let {
                edges.add(it.firstKg)
                edges.add(it.lastKg)
            }
        }
    }
    return visible.weightScale(segment, edges)
}

private fun WeightTrend.clipped(first: Int, last: Int, offset: Float, count: Int): WeightTrend? {
    val left = maxOf(first + 0.5, offset.toDouble())
    val right = minOf(last + 0.5, offset.toDouble() + count)
    if (left >= right) return null
    fun kg(x: Double) = firstKg + (lastKg - firstKg) * (x - first - 0.5) / (last - first)
    return WeightTrend(kg(left), kg(right))
}

internal fun List<ChartBar>.weightScale(
    trend: WeightTrend? = null, edges: List<Double> = emptyList(),
): ChartScale? {
    val values = mapNotNull { it.value } + mapNotNull { it.rollingKg } + edges + listOfNotNull(trend?.firstKg, trend?.lastKg)
    val low = values.minOrNull() ?: return null
    val high = values.max()
    // Оставляем поля у краёв и различимый шаг при изменении на 100 г.
    val halfSpan = maxOf(0.3, (high - low) * 0.6)
    return ChartScale((low + high) / 2, halfSpan)
}

internal fun DrawScope.drawWeight(
    bars: List<ChartBar>, selected: Int, slot: Float, top: Float, bottom: Float,
    accent: Color, scale: ChartScale, trend: WeightTrend?, trendColor: Color,
) {
    fun y(kg: Double) = bottom - (bottom - top) * scale.fraction(kg).toFloat()
    val points = bars.mapIndexedNotNull { index, bar ->
        val kg = bar.value ?: return@mapIndexedNotNull null
        index to Offset((index + 0.5f) * slot, y(kg))
    }
    points.zipWithNext { (_, from), (_, to) ->
        drawLine(accent.copy(alpha = 0.7f), from, to, 2.dp.toPx())
    }
    if (trend != null) {
        drawLine(
            trendColor,
            Offset(points.first().second.x, y(trend.firstKg)),
            Offset(points.last().second.x, y(trend.lastKg)),
            2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())),
        )
    }
    fun rollingPoint(index: Int) = Offset((index + 0.5f) * slot, y(requireNotNull(bars[index].rollingKg)))
    bars.rollingSegments { from, to ->
        drawLine(trendColor, rollingPoint(from), rollingPoint(to), 2.dp.toPx())
    }
    for ((index, point) in points) {
        val radius = if (index == selected) 5.dp.toPx() else 3.dp.toPx()
        drawCircle(accent, minOf(radius, slot * 0.48f), point)
        if (bars[index].rollingKg != null) {
            drawCircle(trendColor, minOf(radius * 0.7f, slot * 0.33f), rollingPoint(index))
        }
    }
}

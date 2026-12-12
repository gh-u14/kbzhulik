package app.kbzhulik.ui.diary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

internal data class WeightScale(val center: Double, val halfSpan: Double) {
    val ticks = listOf(center + halfSpan, center, center - halfSpan)
    fun fraction(kg: Double) = 0.5 + (kg - center) / (2 * halfSpan)
}

internal fun List<ChartBar>.weightScale(): WeightScale? {
    val values = mapNotNull { it.value }
    val low = values.minOrNull() ?: return null
    val high = values.max()
    // Оставляем поля у краёв и различимый шаг при изменении на 100 г.
    val halfSpan = maxOf(0.3, (high - low) * 0.6)
    return WeightScale(maxOf(halfSpan, (low + high) / 2), halfSpan)
}

internal fun DrawScope.drawWeight(
    bars: List<ChartBar>, selected: Int, slot: Float, top: Float, bottom: Float,
    accent: Color, ink: Color, scale: WeightScale,
) {
    for (y in listOf(top, (top + bottom) / 2)) {
        drawLine(ink.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y))
    }
    val points = bars.mapIndexedNotNull { index, bar ->
        val kg = bar.value ?: return@mapIndexedNotNull null
        val y = bottom - (bottom - top) * scale.fraction(kg).toFloat()
        index to Offset((index + 0.5f) * slot, y)
    }
    points.zipWithNext { (_, from), (_, to) ->
        drawLine(accent.copy(alpha = 0.7f), from, to, 2.dp.toPx())
    }
    for ((index, point) in points) {
        val radius = if (index == selected) 5.dp.toPx() else 3.dp.toPx()
        drawCircle(accent, minOf(radius, slot * 0.48f), point)
    }
}

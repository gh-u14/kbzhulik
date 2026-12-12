package app.kbzhulik.ui.diary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

internal fun List<ChartBar>.weightScale(): ChartScale? {
    val values = mapNotNull { it.value }
    val low = values.minOrNull() ?: return null
    val high = values.max()
    // Оставляем поля у краёв и различимый шаг при изменении на 100 г.
    val halfSpan = maxOf(0.3, (high - low) * 0.6)
    return ChartScale(maxOf(halfSpan, (low + high) / 2), halfSpan)
}

internal fun DrawScope.drawWeight(
    bars: List<ChartBar>, selected: Int, slot: Float, top: Float, bottom: Float,
    accent: Color, ink: Color, scale: ChartScale,
) {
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

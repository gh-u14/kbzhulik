package app.kbzhulik.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Целые килограммы и одна десятая для выбора веса. */
data class WeightParts(val whole: Int, val tenth: Int) {
    val kg: Double get() = whole + tenth / 10.0
}

/**
 * Диапазон колеса веса. В базе по-прежнему может лежать любое положительное число;
 * колесо показывает ближайшую десятую внутри диапазона.
 */
object BodyWeight {
    const val MIN_WHOLE = 30
    const val MAX_WHOLE = 250
    val default = WeightParts(70, 0)

    private val minTenths = MIN_WHOLE * 10
    private val maxTenths = MAX_WHOLE * 10 + 9

    /** Ближайшая десятая, половина вверх. Нечисло и края диапазона прижимаются к границе. */
    fun partsOf(kg: Double): WeightParts {
        if (!kg.isFinite()) return default
        val tenths = BigDecimal.valueOf(kg).setScale(1, RoundingMode.HALF_UP).movePointRight(1).toInt()
        val clamped = tenths.coerceIn(minTenths, maxTenths)
        return WeightParts(clamped / 10, clamped % 10)
    }
}

package app.kbzhulik.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.floor

/** Округление только для показа. Правила и разделитель — как в `project_k/src/lib/format.ts`. */
object Format {
    /** Ккал — до целого, половина округляется вверх, как `Math.round`. */
    fun kcal(value: Double): String = floor(value + 0.5).toLong().toString()

    /** Граммы на карточке дневника — до целого, половина округляется вверх, как `kcal`. */
    fun grams(value: Double): String = floor(value + 0.5).toLong().toString()

    /** БЖУ — до одного знака, десятичная запятая. */
    fun macro(value: Double): String {
        if (!value.isFinite()) return "—"
        val rounded = if ((value * 10).isFinite()) floor(value * 10 + 0.5) / 10 else value
        return BigDecimal.valueOf(rounded).setScale(1, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
    }

    /** Число для поля ввода: до шести знаков, без хвостовых нулей, запятая. */
    fun inputNumber(value: Double): String {
        if (!value.isFinite()) return ""
        val scaled = value * 1e6
        val rounded = BigDecimal.valueOf(if (scaled.isFinite()) floor(scaled + 0.5) / 1e6 else value)
        val text = if (rounded.signum() == 0) "0" else rounded.stripTrailingZeros().toPlainString()
        return text.replace('.', ',')
    }
}

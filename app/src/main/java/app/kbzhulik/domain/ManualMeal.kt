package app.kbzhulik.domain

import kotlin.math.abs

/** Только ввод пользователя за всю порцию. null означает автоматический расчёт. */
data class ManualMeal(
    val kcal: Double? = null,
    val protein: Double? = null,
    val fat: Double? = null,
    val carbs: Double? = null,
) {
    companion object {
        const val DEFAULT_NAME = "Непредвиденная трапеза"
        const val KIND = "manual"
    }

    val energy = (protein ?: 0.0) * 4 + (fat ?: 0.0) * 9 + (carbs ?: 0.0) * 4
    private val missing = (if (protein == null) 4 else 0) +
        (if (fat == null) 9 else 0) + (if (carbs == null) 4 else 0)
    private val remainder = (kcal ?: energy) - energy
    private val grams = if (missing == 0) 0.0 else remainder.coerceAtLeast(0.0) / missing
    val total = Nutrients(kcal ?: energy, protein ?: grams, fat ?: grams, carbs ?: grams)
    val mismatch = (remainder < 0 || missing == 0) &&
        abs(remainder) > 4 * Math.ulp(maxOf(energy, kcal ?: energy))

    fun validFor(mass: Double): Boolean {
        val values = listOfNotNull(kcal, protein, fat, carbs)
        return values.isNotEmpty() && values.all { it.isFinite() && it >= 0 } &&
            mass.isFinite() && mass > 0 && ((energy + total.kcal) * maxOf(100 / mass, 10.0)).isFinite()
    }
}

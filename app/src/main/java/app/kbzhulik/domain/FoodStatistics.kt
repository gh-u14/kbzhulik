package app.kbzhulik.domain

import java.time.LocalDate

internal data class FoodDay(
    val date: LocalDate,
    val portions: Int,
    val grams: Double,
    val nutrients: Nutrients,
)

internal class FoodStatisticsModes(
    val direct: FoodStatistics,
    val includingRecipes: FoodStatistics = direct,
)

internal class FoodStatistics(
    val name: String,
    val start: LocalDate,
    val dayCount: Int,
    val history: List<FoodDay>,
) {
    val portions = history.sumOf { it.portions }
    val grams = history.sumOf { it.grams }
    val average = if (portions > 0) grams / portions else null
    val nutrients = Nutrition.sum(history.map { it.nutrients })
    val days = history.associateBy { it.date }
}

/** Each product contributes at most one portion per diary entry. */
internal fun RecipeDetails.productPortions(grams: Double): Map<String, Double> =
    portionIngredients(grams).groupingBy { it.productId }.fold(0.0) { total, part -> total + part.grams }

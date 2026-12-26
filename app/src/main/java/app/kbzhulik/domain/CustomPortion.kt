package app.kbzhulik.domain

data class CustomIngredient(
    val productId: String,
    val name: String,
    val per100: Nutrients,
    val original: Double,
    val grams: Double,
)

/** Граммы в момент правки. Изменение размера порции масштабирует обе колонки. */
data class CustomPortion(val unitGrams: Double, val items: List<CustomIngredient>) {
    val mass = items.sumOf { it.grams }
    val originalMass = items.sumOf { it.original }
    val per100 = Nutrition.sum(items.map { Nutrition.scale(it.per100, it.grams / mass) })
    val changed = items.any { kotlin.math.abs(it.grams - it.original) > 0.0000005 }

    fun rows(grams: Double) = items.map {
        val weight = it.grams * (grams / mass)
        PortionIngredient(it.productId, it.name, weight, Nutrition.portion(it.per100, weight))
    }

    fun edit(grams: Double, index: Int, value: Double): CustomPortion {
        val factor = grams / mass
        return copy(items = items.mapIndexed { i, part ->
            part.copy(original = part.original * factor, grams = if (i == index) value else part.grams * factor)
        })
    }

    companion object {
        fun from(details: RecipeDetails, grams: Double) = CustomPortion(
            details.recipe.cookedWeightGrams,
            details.portionIngredients(grams).map {
                CustomIngredient(it.productId, it.name, details.products.getValue(it.productId).per100, it.grams, it.grams)
            },
        )
    }
}

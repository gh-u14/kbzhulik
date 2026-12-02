package app.kbzhulik.domain

// Полная точность. Округление — только в Format.kt.
// Калории вводятся с этикетки и не вычисляются по 4/9/4.

object Nutrition {
    fun scale(value: Nutrients, factor: Double): Nutrients = Nutrients(
        kcal = value.kcal * factor,
        protein = value.protein * factor,
        fat = value.fat * factor,
        carbs = value.carbs * factor,
    )

    fun sum(values: List<Nutrients>): Nutrients = values.fold(Nutrients.Zero) { total, value ->
        Nutrients(
            kcal = total.kcal + value.kcal,
            protein = total.protein + value.protein,
            fat = total.fat + value.fat,
            carbs = total.carbs + value.carbs,
        )
    }

    class IngredientPart(val per100: Nutrients, val grams: Double)

    class RecipeResult(val total: Nutrients, val per100: Nutrients)

    /** `null`, если нет ингредиентов или масса готового блюда не больше нуля. */
    fun recipe(parts: List<IngredientPart>, cookedWeightGrams: Double): RecipeResult? {
        if (parts.isEmpty() || !(cookedWeightGrams > 0)) return null
        val total = sum(parts.map { scale(it.per100, it.grams / 100) })
        return RecipeResult(total = total, per100 = scale(total, 100 / cookedWeightGrams))
    }

    /** КБЖУ блюда на 100 г или `null`, если продукт неизвестен, масса некорректна или ингредиентов нет. */
    fun recipePer100(recipe: Recipe, products: Map<String, Product>): Nutrients? {
        if (recipe.ingredients.isEmpty()) return null
        val parts = ArrayList<IngredientPart>(recipe.ingredients.size)
        for (ingredient in recipe.ingredients) {
            val product = products[ingredient.productId]
            if (product == null || !(ingredient.grams > 0)) return null
            parts += IngredientPart(product.per100, ingredient.grams)
        }
        return recipe(parts, recipe.cookedWeightGrams)?.per100
    }

    fun portion(per100: Nutrients, portionGrams: Double): Nutrients = scale(per100, portionGrams / 100)

    fun entry(entry: DiaryEntry): Nutrients = portion(entry.per100, entry.portionGrams)

    fun summarize(entries: List<DiaryEntry>): Nutrients = sum(entries.map(::entry))
}

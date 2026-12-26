package app.kbzhulik.domain

// Полная точность. Округление — только в Format.kt.
// Калории вводятся с этикетки и не вычисляются по 4/9/4.

/** Какое поле порции пользователь правил последним. Сохраняются граммы. */
enum class PortionField { Grams, Share }

data class PortionIngredient(val productId: String, val name: String, val grams: Double, val nutrients: Nutrients)

data class RecipeDetails(val recipe: Recipe, val products: Map<String, Product>) {
    val per100 = Nutrition.recipePer100(recipe, products)

    fun portionIngredients(grams: Double): List<PortionIngredient> {
        // recipePer100 проверяет весь состав, включая наличие каждого продукта.
        if (per100 == null) return emptyList()
        val share = Nutrition.shareForGrams(grams, recipe.cookedWeightGrams)
        return recipe.ingredients.map { ingredient ->
            val product = products.getValue(ingredient.productId)
            val mass = ingredient.grams * share
            PortionIngredient(product.id, product.name, mass, Nutrition.portion(product.per100, mass))
        }
    }
}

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
        if (recipe.ingredients.isEmpty() || !recipe.cookedWeightGrams.isFinite()) return null
        val parts = ArrayList<IngredientPart>(recipe.ingredients.size)
        for (ingredient in recipe.ingredients) {
            val product = products[ingredient.productId]
            if (product == null || !ingredient.grams.isFinite() || !(ingredient.grams > 0)) return null
            parts += IngredientPart(product.per100, ingredient.grams)
        }
        return recipe(parts, recipe.cookedWeightGrams)?.per100
    }

    /** Граммы одной целой доли продукта, если масса упаковки не задана: 100% = 100 г. */
    const val PRODUCT_SHARE_GRAMS = 100.0

    /** Единица доли продукта: [packageGrams], если оно больше нуля, иначе 100 г. */
    fun productShareGrams(packageGrams: Double?): Double =
        packageGrams?.takeIf { it.isFinite() && it > 0.0 } ?: PRODUCT_SHARE_GRAMS

    /** На экране доля вводится в процентах. 100 — одна единица: 100 г продукта или всё блюдо. */
    const val SHARE_PERCENT = 100.0

    /** [share] — доля как коэффициент: 1 = одна единица. */
    fun gramsForShare(share: Double, unitGrams: Double): Double = share * unitGrams

    /** Доля как коэффициент: 1 = одна единица. */
    fun shareForGrams(grams: Double, unitGrams: Double): Double = grams / unitGrams

    fun gramsForPercent(percent: Double, unitGrams: Double): Double =
        gramsForShare(percent / SHARE_PERCENT, unitGrams)

    fun percentForGrams(grams: Double, unitGrams: Double): Double =
        shareForGrams(grams, unitGrams) * SHARE_PERCENT

    /**
     * Текст парного поля порции. Доля на экране — проценты.
     * Пустой ввод даёт пустую строку. Неверное или неполное значение даёт `null`.
     */
    fun mirrorPortion(raw: String, unitGrams: Double, fromGrams: Boolean): String? {
        if (!(unitGrams > 0.0)) return null
        if (raw.isBlank()) return ""
        val parsed = if (fromGrams) PortionCalculation.parse(raw) else DecimalInput.parse(raw, NumberKind.Positive)
        if (parsed !is ParseResult.Ok) return null
        val other = if (fromGrams) percentForGrams(parsed.value, unitGrams) else gramsForPercent(parsed.value, unitGrams)
        return other.takeIf { it.isFinite() }?.let(Format::inputNumber)
    }

    /** Порция = КБЖУ источника на 100 г × масса записи / 100. */
    fun portion(per100: Nutrients, portionGrams: Double): Nutrients = scale(per100, portionGrams / 100)

    /**
     * Подставляет источник показа в запись. Граммы не меняет.
     * [sourceName] == null — позиции нет, остаётся снимок.
     * Имя есть, а [sourcePer100] == null — блюдо не считается, КБЖУ берутся из снимка.
     */
    fun applySource(entry: DiaryEntry, sourceName: String?, sourcePer100: Nutrients?): DiaryEntry {
        if (entry.manual != null || sourceName == null) return entry
        val per100 = entry.custom?.per100 ?: sourcePer100 ?: entry.per100
        if (sourceName == entry.nameSnapshot && per100 == entry.per100) return entry
        return entry.copy(nameSnapshot = sourceName, per100 = per100)
    }

    /** КБЖУ записи: [DiaryEntry.per100] уже источник показа — словарь или запасной снимок. */
    fun entry(entry: DiaryEntry): Nutrients = entry.manual?.total ?: portion(entry.per100, entry.portionGrams)

    fun summarize(entries: List<DiaryEntry>): Nutrients = sum(entries.map(::entry))
}

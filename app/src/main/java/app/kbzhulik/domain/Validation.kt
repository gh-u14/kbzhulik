package app.kbzhulik.domain

import java.util.Locale

/** Ключи ошибок формы: поля продукта и блюда. Для строк ингредиентов — [ingredientProduct] и [ingredientGrams]. */
object FormKeys {
    const val NAME = "name"
    const val KCAL = "kcal"
    const val PROTEIN = "protein"
    const val FAT = "fat"
    const val CARBS = "carbs"
    const val INGREDIENTS = "ingredients"
    const val GRAMS = "grams"
    const val SHARE = "share"
    const val PACKAGE_GRAMS = "packageGrams"

    fun ingredientProduct(index: Int) = "ingredient-$index-product"
    fun ingredientGrams(index: Int) = "ingredient-$index-grams"
}

sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>
    data class Invalid(val errors: Map<String, FieldError>) : ValidationResult<Nothing>
}

data class ProductForm(
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    /** `null` — поле пустое, масса упаковки не задана. */
    val packageGrams: Double? = null,
    val tags: List<String> = emptyList(),
)

data class RecipeForm(
    val name: String,
    val cookedWeightGrams: Double,
    val ingredients: List<RecipeIngredient>,
    val tags: List<String> = emptyList(),
)

data class IngredientInput(val productId: String, val grams: String)

object Validation {
    private val ru: Locale = Locale.forLanguageTag("ru")

    private fun nameError(name: String): FieldError? = if (name.isBlank()) FieldError.NameRequired else null

    /**
     * Поле «Тэги»: куски через запятую, края обрезаются, пустые куски отбрасываются.
     * Повтор без учёта регистра схлопывается, остаётся первое написание.
     */
    fun parseTags(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return normalizeTags(raw.split(','))
    }

    /** То же схлопывание для уже разделённого списка: обрезка, пустые строки, повтор регистра. */
    fun normalizeTags(tags: Iterable<String>): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (raw in tags) {
            val tag = raw.trim()
            if (tag.isEmpty()) continue
            if (seen.add(tag.lowercase(ru))) result += tag
        }
        return result
    }

    fun product(
        name: String,
        kcal: String,
        protein: String,
        fat: String,
        carbs: String,
        packageGrams: String = "",
        tags: String = "",
    ): ValidationResult<ProductForm> {
        val errors = LinkedHashMap<String, FieldError>()
        nameError(name)?.let { errors[FormKeys.NAME] = it }
        val k = DecimalInput.parse(kcal, NumberKind.NonNegative)
        val p = DecimalInput.parse(protein, NumberKind.NonNegative)
        val f = DecimalInput.parse(fat, NumberKind.NonNegative)
        val c = DecimalInput.parse(carbs, NumberKind.NonNegative)
        (k as? ParseResult.Error)?.let { errors[FormKeys.KCAL] = it.error }
        (p as? ParseResult.Error)?.let { errors[FormKeys.PROTEIN] = it.error }
        (f as? ParseResult.Error)?.let { errors[FormKeys.FAT] = it.error }
        (c as? ParseResult.Error)?.let { errors[FormKeys.CARBS] = it.error }
        val pack = optionalPositive(packageGrams)
        (pack as? ParseResult.Error)?.let { errors[FormKeys.PACKAGE_GRAMS] = it.error }
        if (errors.isNotEmpty() || k !is ParseResult.Ok || p !is ParseResult.Ok || f !is ParseResult.Ok || c !is ParseResult.Ok) {
            return ValidationResult.Invalid(errors)
        }
        return ValidationResult.Valid(
            ProductForm(
                name.trim(),
                k.value,
                p.value,
                f.value,
                c.value,
                (pack as? ParseResult.Ok)?.value,
                parseTags(tags),
            ),
        )
    }

    /** Пустая строка — значение не задано. Ноль и отрицательное — ошибка, не ноль в базе. */
    private fun optionalPositive(raw: String): ParseResult? {
        if (raw.isBlank()) return null
        return DecimalInput.parse(raw, NumberKind.Positive)
    }

    /** Масса всего блюда — сумма масс ингредиентов. Поле готового блюда форма не спрашивает. */
    fun recipe(
        name: String,
        ingredients: List<IngredientInput>,
        knownProductIds: Set<String>,
        tags: String = "",
    ): ValidationResult<RecipeForm> {
        val errors = LinkedHashMap<String, FieldError>()
        nameError(name)?.let { errors[FormKeys.NAME] = it }
        if (ingredients.isEmpty()) errors[FormKeys.INGREDIENTS] = FieldError.NeedIngredient
        val parsed = ArrayList<RecipeIngredient>()
        ingredients.forEachIndexed { index, row ->
            val known = row.productId.isNotEmpty() && row.productId in knownProductIds
            if (!known) errors[FormKeys.ingredientProduct(index)] = FieldError.PickProduct
            val grams = DecimalInput.parse(row.grams, NumberKind.Positive)
            if (grams is ParseResult.Error) errors[FormKeys.ingredientGrams(index)] = grams.error
            if (known && grams is ParseResult.Ok) parsed += RecipeIngredient(row.productId, grams.value)
        }
        if (errors.isNotEmpty()) return ValidationResult.Invalid(errors)
        val whole = parsed.sumOf { it.grams }
        return ValidationResult.Valid(RecipeForm(name.trim(), whole, parsed, parseTags(tags)))
    }

    fun portionGrams(raw: String): ValidationResult<Double> =
        when (val parsed = DecimalInput.parse(raw, NumberKind.Positive)) {
            is ParseResult.Ok -> ValidationResult.Valid(parsed.value)
            is ParseResult.Error -> ValidationResult.Invalid(mapOf(FormKeys.GRAMS to parsed.error))
        }

    fun portionShare(raw: String): ValidationResult<Double> =
        when (val parsed = DecimalInput.parse(raw, NumberKind.Positive)) {
            is ParseResult.Ok -> ValidationResult.Valid(parsed.value)
            is ParseResult.Error -> ValidationResult.Invalid(mapOf(FormKeys.SHARE to parsed.error))
        }
}

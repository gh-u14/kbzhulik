package app.kbzhulik.domain

enum class FoodKind(val json: String) {
    Product("product"),
    Recipe("recipe"),
    ;

    companion object {
        fun fromJson(value: String): FoodKind? = entries.firstOrNull { it.json == value }
    }
}

/** Значения КБЖУ без промежуточного округления. Округление — только при показе, см. [Format]. */
data class Nutrients(
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
) {
    companion object {
        val Zero = Nutrients(0.0, 0.0, 0.0, 0.0)
    }
}

data class Product(
    val id: String,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long?,
    /** Масса упаковки, г. `null` — не задана, доля порции считается от 100 г. */
    val packageGrams: Double? = null,
    /** Дополнительные имена для поиска. В запись дневника не попадают. */
    val tags: List<String> = emptyList(),
) {
    val per100: Nutrients get() = Nutrients(kcal, protein, fat, carbs)
}

data class RecipeIngredient(
    val productId: String,
    val grams: Double,
)

data class Recipe(
    val id: String,
    val name: String,
    val ingredients: List<RecipeIngredient>,
    val cookedWeightGrams: Double,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long?,
    /** Дополнительные имена для поиска. В запись дневника не попадают. */
    val tags: List<String> = emptyList(),
)

/**
 * Запись дневника. Масса порции принадлежит записи.
 * [nameSnapshot] и [per100] — запасной снимок, а не источник показа:
 * пока позиция есть в базе, обычная запись считается по словарю.
 * Для индивидуального состава [custom] сохраняются собственные КБЖУ.
 * Снимок нужен, если позицию удалили, и пишется в файл резервной копии.
 */
data class DiaryEntry(
    val id: String,
    val date: String,
    val foodKind: FoodKind?,
    val foodId: String,
    val nameSnapshot: String,
    val portionGrams: Double,
    val per100: Nutrients,
    val createdAt: Long,
    val updatedAt: Long,
    /** Состав при выборе еды. Не меняется при обновлении словаря. */
    val labelPer100: Nutrients = per100,
    val manual: ManualMeal? = null,
    val custom: CustomPortion? = null,
)

data class WeightRecord(
    val date: String,
    val kg: Double,
    val updatedAt: Long,
)

data class FoodSummary(
    val kind: FoodKind,
    val id: String,
    val name: String,
    val archived: Boolean,
    val lastUsedAt: Long?,
    /** `null`, если КБЖУ блюда не удаётся рассчитать. */
    val per100: Nutrients?,
    /** Граммы одной доли: у продукта масса упаковки или 100 г, у блюда масса всего блюда. */
    val shareGrams: Double = 100.0,
    /** Масса упаковки продукта, г. `null` — не задана; у блюда всегда `null`. */
    val packageGrams: Double? = null,
    /** Дополнительные имена для поиска. В списках не показываются. */
    val tags: List<String> = emptyList(),
)

data class FoodRef(val kind: FoodKind, val id: String)

data class DayData(
    val entries: List<DiaryEntry>,
    val weight: WeightRecord?,
)

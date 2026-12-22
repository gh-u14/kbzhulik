package app.kbzhulik.domain

import kotlinx.coroutines.flow.Flow

/**
 * Хранилище без привязки к Room: реализация в `data`, подмена в unit-тестах.
 * Методы `put*` вставляют или заменяют строку целиком.
 */
interface DiaryStore {
    suspend fun products(): List<Product>
    suspend fun productsById(ids: Set<String>): List<Product> = products().filter { it.id in ids }
    suspend fun recipesById(ids: Set<String>): List<Recipe> = recipes().filter { it.id in ids }
    suspend fun product(id: String): Product?
    suspend fun recipes(): List<Recipe>
    suspend fun recipe(id: String): Recipe?
    suspend fun putProduct(product: Product)
    suspend fun putRecipe(recipe: Recipe)
    suspend fun deleteProduct(id: String)
    suspend fun deleteRecipe(id: String)
    suspend fun setLastUsed(kind: FoodKind, id: String, at: Long)

    fun filledDates(first: String, last: String): Flow<Set<String>>
    suspend fun entriesOn(date: String): List<DiaryEntry>
    suspend fun entry(id: String): DiaryEntry?
    suspend fun entriesBetween(first: String, last: String): List<DiaryEntry>
    suspend fun allEntries(): List<DiaryEntry>

    /** Последняя по времени добавления порция независимо от даты дневника. */
    suspend fun lastPortionGrams(kind: FoodKind, foodId: String): Double?

    /** Записи, которые ссылаются на позицию [foodId] вида [kind]. */
    suspend fun entriesOf(kind: FoodKind, foodId: String): List<DiaryEntry>
    suspend fun putEntry(entry: DiaryEntry)
    suspend fun deleteEntry(id: String)

    suspend fun weight(date: String): WeightRecord?
    suspend fun weightsBetween(first: String, last: String): List<WeightRecord>
    suspend fun allWeights(): List<WeightRecord>
    suspend fun putWeight(weight: WeightRecord)
    suspend fun deleteWeight(date: String)

    suspend fun goalHistory(): List<GoalChange>
    suspend fun goalsOn(date: String): List<GoalChange>
    suspend fun putGoal(change: GoalChange)
    suspend fun deleteGoal(metric: NutrientMetric, date: String)

    /** Заменяет все данные. Вызывается внутри [transaction]. */
    suspend fun replaceAll(data: BackupFile)

    /** Всё, что выполнено в [block], применяется целиком или не применяется вовсе. */
    suspend fun <T> transaction(block: suspend () -> T): T
}

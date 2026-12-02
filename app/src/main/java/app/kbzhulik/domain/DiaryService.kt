package app.kbzhulik.domain

import java.time.Instant
import java.util.UUID

data class ProductInput(
    val id: String? = null,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
)

data class RecipeInput(
    val id: String? = null,
    val name: String,
    val ingredients: List<RecipeIngredient>,
    val cookedWeightGrams: Double,
)

/**
 * Операции над словарём, дневником, весом и резервной копией.
 * Повторяет `project_k/src/db/repository.ts`.
 */
class DiaryService(
    private val store: DiaryStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private class ResolvedFood(val name: String, val per100: Nutrients)

    private fun assertPortion(grams: Double) {
        if (!grams.isFinite() || !(grams > 0)) throw DomainException(DomainError.InvalidPortion)
    }

    private fun assertName(name: String) {
        if (name.isBlank()) throw DomainException(DomainError.NameRequired)
    }

    private fun assertNutrient(value: Double) {
        if (!value.isFinite() || value < 0) throw DomainException(DomainError.InvalidNutrient)
    }

    private suspend fun resolveFood(kind: FoodKind, id: String, allowArchived: Boolean): ResolvedFood {
        if (kind == FoodKind.Product) {
            val product = store.product(id)
            if (product == null || (product.archived && !allowArchived)) throw DomainException(DomainError.ProductUnavailable)
            return ResolvedFood(product.name, product.per100)
        }
        val recipe = store.recipe(id)
        if (recipe == null || (recipe.archived && !allowArchived)) throw DomainException(DomainError.RecipeUnavailable)
        val products = store.products().associateBy { it.id }
        val per100 = Nutrition.recipePer100(recipe, products) ?: throw DomainException(DomainError.RecipeNotCalculable)
        return ResolvedFood(recipe.name, per100)
    }

    private suspend fun touch(kind: FoodKind, id: String, at: Long) = store.setLastUsed(kind, id, at)

    // ---------- словарь ----------

    suspend fun listFoodSummaries(): List<FoodSummary> {
        val products = store.products()
        val recipes = store.recipes()
        val productMap = products.associateBy { it.id }
        val productSummaries = products.map {
            FoodSummary(FoodKind.Product, it.id, it.name, it.archived, it.lastUsedAt, it.per100, Nutrition.PRODUCT_SHARE_GRAMS)
        }
        val recipeSummaries = recipes.map {
            FoodSummary(
                FoodKind.Recipe,
                it.id,
                it.name,
                it.archived,
                it.lastUsedAt,
                Nutrition.recipePer100(it, productMap),
                it.cookedWeightGrams,
            )
        }
        return productSummaries + recipeSummaries
    }

    suspend fun getFoodSummary(kind: FoodKind, id: String): FoodSummary? =
        listFoodSummaries().firstOrNull { it.kind == kind && it.id == id }

    suspend fun getProduct(id: String): Product? = store.product(id)

    suspend fun getRecipe(id: String): Recipe? = store.recipe(id)

    suspend fun saveProduct(input: ProductInput): String {
        assertName(input.name)
        assertNutrient(input.kcal)
        assertNutrient(input.protein)
        assertNutrient(input.fat)
        assertNutrient(input.carbs)
        val name = input.name.trim()
        val at = now()
        if (input.id != null) {
            val existing = store.product(input.id) ?: throw DomainException(DomainError.ProductNotFound)
            store.putProduct(
                existing.copy(
                    name = name,
                    kcal = input.kcal,
                    protein = input.protein,
                    fat = input.fat,
                    carbs = input.carbs,
                    updatedAt = at,
                ),
            )
            return existing.id
        }
        val id = newId()
        store.putProduct(
            Product(
                id = id,
                name = name,
                kcal = input.kcal,
                protein = input.protein,
                fat = input.fat,
                carbs = input.carbs,
                archived = false,
                createdAt = at,
                updatedAt = at,
                lastUsedAt = null,
            ),
        )
        return id
    }

    suspend fun saveRecipe(input: RecipeInput): String {
        assertName(input.name)
        if (input.ingredients.isEmpty()) throw DomainException(DomainError.NeedIngredient)
        if (!input.cookedWeightGrams.isFinite() || !(input.cookedWeightGrams > 0)) {
            throw DomainException(DomainError.InvalidCookedWeight)
        }
        for (ingredient in input.ingredients) {
            if (!ingredient.grams.isFinite() || !(ingredient.grams > 0)) throw DomainException(DomainError.InvalidIngredientWeight)
            if (store.product(ingredient.productId) == null) throw DomainException(DomainError.UnknownIngredientProduct)
        }
        val name = input.name.trim()
        val ingredients = input.ingredients.map { it.copy() }
        val at = now()
        if (input.id != null) {
            val existing = store.recipe(input.id) ?: throw DomainException(DomainError.RecipeNotFound)
            store.putRecipe(
                existing.copy(name = name, ingredients = ingredients, cookedWeightGrams = input.cookedWeightGrams, updatedAt = at),
            )
            return existing.id
        }
        val id = newId()
        store.putRecipe(
            Recipe(
                id = id,
                name = name,
                ingredients = ingredients,
                cookedWeightGrams = input.cookedWeightGrams,
                archived = false,
                createdAt = at,
                updatedAt = at,
                lastUsedAt = null,
            ),
        )
        return id
    }

    /** Удаление из словаря — архивирование: история и существующие рецепты продолжают считаться. */
    suspend fun archiveFood(kind: FoodKind, id: String) {
        val at = now()
        if (kind == FoodKind.Product) {
            val existing = store.product(id) ?: throw DomainException(DomainError.FoodNotFound)
            store.putProduct(existing.copy(archived = true, updatedAt = at))
            return
        }
        val existing = store.recipe(id) ?: throw DomainException(DomainError.FoodNotFound)
        store.putRecipe(existing.copy(archived = true, updatedAt = at))
    }

    /** Возвращает архивную позицию в словарь. */
    suspend fun restoreFood(kind: FoodKind, id: String) {
        val at = now()
        if (kind == FoodKind.Product) {
            val existing = store.product(id) ?: throw DomainException(DomainError.FoodNotFound)
            store.putProduct(existing.copy(archived = false, updatedAt = at))
            return
        }
        val existing = store.recipe(id) ?: throw DomainException(DomainError.FoodNotFound)
        store.putRecipe(existing.copy(archived = false, updatedAt = at))
    }

    /**
     * Удаляет архивную позицию навсегда. Записи дневника не меняет: у них свой снимок.
     * Продукт, который ещё входит в блюдо, не удаляется.
     */
    suspend fun deleteFood(kind: FoodKind, id: String) {
        if (kind == FoodKind.Product) {
            val existing = store.product(id) ?: throw DomainException(DomainError.FoodNotFound)
            if (!existing.archived) throw DomainException(DomainError.FoodNotFound)
            val used = store.recipes().any { recipe -> recipe.ingredients.any { it.productId == id } }
            if (used) throw DomainException(DomainError.ProductInUse)
            store.deleteProduct(id)
            return
        }
        val existing = store.recipe(id) ?: throw DomainException(DomainError.FoodNotFound)
        if (!existing.archived) throw DomainException(DomainError.FoodNotFound)
        store.deleteRecipe(id)
    }

    // ---------- дневник ----------

    suspend fun loadDay(date: String): DayData = DayData(
        entries = store.entriesOn(date),
        weight = store.weight(date),
    )

    suspend fun getEntry(id: String): DiaryEntry? = store.entry(id)

    /** Записывает порцию со снимком КБЖУ на 100 г и обновляет `lastUsedAt` одной транзакцией. */
    suspend fun addEntry(date: String, kind: FoodKind, foodId: String, portionGrams: Double): DiaryEntry {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        assertPortion(portionGrams)
        val snapshot = resolveFood(kind, foodId, allowArchived = false)
        val at = now()
        val entry = DiaryEntry(
            id = newId(),
            date = date,
            foodKind = kind,
            foodId = foodId,
            nameSnapshot = snapshot.name,
            portionGrams = portionGrams,
            per100 = snapshot.per100,
            createdAt = at,
            updatedAt = at,
        )
        store.transaction {
            store.putEntry(entry)
            touch(kind, foodId, at)
        }
        return entry
    }

    /**
     * Меняет массу порции. Без [food] расчёт идёт по сохранённому снимку.
     * Явно выбранная позиция создаёт новый снимок.
     */
    suspend fun updateEntry(id: String, portionGrams: Double, food: FoodRef? = null) {
        val existing = store.entry(id) ?: throw DomainException(DomainError.EntryNotFound)
        assertPortion(portionGrams)
        val at = now()
        if (food != null) {
            val snapshot = resolveFood(food.kind, food.id, allowArchived = false)
            store.transaction {
                store.putEntry(
                    existing.copy(
                        portionGrams = portionGrams,
                        foodKind = food.kind,
                        foodId = food.id,
                        nameSnapshot = snapshot.name,
                        per100 = snapshot.per100,
                        updatedAt = at,
                    ),
                )
                touch(food.kind, food.id, at)
            }
            return
        }
        store.putEntry(existing.copy(portionGrams = portionGrams, updatedAt = at))
    }

    suspend fun deleteEntry(id: String) = store.deleteEntry(id)

    /** `kg == null` удаляет запись веса за [date]. */
    suspend fun setWeight(date: String, kg: Double?) {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        if (kg == null) {
            store.deleteWeight(date)
            return
        }
        if (!kg.isFinite() || !(kg > 0)) throw DomainException(DomainError.InvalidWeight)
        store.putWeight(WeightRecord(date, kg, now()))
    }

    // ---------- резервная копия ----------

    suspend fun exportBackup(at: Instant = Instant.ofEpochMilli(now())): BackupFile =
        Backup.create(
            products = store.products(),
            recipes = store.recipes(),
            entries = store.allEntries(),
            weights = store.allWeights(),
            exportedAt = at,
        )

    /** Заменяет все данные одной транзакцией. Ошибка внутри оставляет прежние строки. */
    suspend fun importBackup(data: BackupFile) {
        if (data.formatVersion != Backup.FORMAT_VERSION) throw DomainException(DomainError.BackupInvalid)
        store.transaction { store.replaceAll(data) }
    }
}

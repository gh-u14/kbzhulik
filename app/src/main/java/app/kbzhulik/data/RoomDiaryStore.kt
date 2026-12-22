package app.kbzhulik.data

import androidx.room.useReaderConnection
import androidx.room.withTransaction
import app.kbzhulik.domain.BackupFile
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.domain.DiaryStore
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.GoalChange
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Product
import app.kbzhulik.domain.Recipe
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.WeightRecord
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomDiaryStore(openDatabase: () -> AppDatabase) : DiaryStore {
    constructor(db: AppDatabase) : this({ db })

    private val db by lazy(openDatabase)
    private val products get() = db.products()
    private val recipes get() = db.recipes()
    private val diary get() = db.diary()
    private val weights get() = db.weights()
    private val goals get() = db.goals()

    override suspend fun products(): List<Product> = products.all().map { it.toDomain() }

    override suspend fun productsById(ids: Set<String>) =
        ids.chunked(900).flatMap { batch -> products.byIds(batch).map { it.toDomain() } }

    override suspend fun recipesById(ids: Set<String>) = ids.chunked(900).flatMap { batch ->
        val ingredients = recipes.ingredientsByIds(batch).groupBy { it.recipeId }
        recipes.byIds(batch).map { it.toDomain(ingredients[it.id].orEmpty()) }
    }

    override suspend fun product(id: String): Product? = products.get(id)?.toDomain()

    override suspend fun recipes(): List<Recipe> {
        val ingredients = recipes.allIngredients().groupBy { it.recipeId }
        return recipes.all().map { it.toDomain(ingredients[it.id].orEmpty()) }
    }

    override suspend fun recipe(id: String): Recipe? =
        recipes.get(id)?.toDomain(recipes.ingredients(id))

    override suspend fun putProduct(product: Product) = products.upsert(product.toEntity())

    override suspend fun putRecipe(recipe: Recipe) = db.withTransaction {
        recipes.upsert(recipe.toEntity())
        recipes.deleteIngredients(recipe.id)
        recipes.upsertIngredients(recipe.ingredientEntities())
    }

    override suspend fun deleteProduct(id: String) = products.delete(id)

    override suspend fun deleteRecipe(id: String) = db.withTransaction {
        recipes.deleteIngredients(id)
        recipes.delete(id)
    }

    override suspend fun setLastUsed(kind: FoodKind, id: String, at: Long) {
        if (kind == FoodKind.Product) products.setLastUsed(id, at) else recipes.setLastUsed(id, at)
    }

    override fun filledDates(first: String, last: String) =
        db.invalidationTracker.createFlow("diary_entries", "weights").map {
            db.useReaderConnection { connection ->
                connection.usePrepared(
                    """
                    SELECT date FROM diary_entries WHERE date BETWEEN ?1 AND ?2
                    UNION
                    SELECT date FROM weights WHERE date BETWEEN ?1 AND ?2
                    """.trimIndent(),
                ) { statement ->
                    statement.bindText(1, first)
                    statement.bindText(2, last)
                    buildSet { while (statement.step()) add(statement.getText(0)) }
                }
            }
        }.distinctUntilChanged()

    override suspend fun entriesOn(date: String): List<DiaryEntry> = diary.on(date).map { it.toDomain() }

    override suspend fun entry(id: String): DiaryEntry? = diary.get(id)?.toDomain()

    override suspend fun entriesBetween(first: String, last: String) =
        diary.between(first, last).map { it.toDomain() }

    override suspend fun allEntries(): List<DiaryEntry> = diary.all().map { it.toDomain() }

    override suspend fun lastPortionGrams(kind: FoodKind, foodId: String) =
        diary.lastPortionGrams(kind.json, foodId)

    override suspend fun entriesOf(kind: FoodKind, foodId: String): List<DiaryEntry> =
        diary.ofFood(kind.json, foodId).map { it.toDomain() }

    override suspend fun putEntry(entry: DiaryEntry) = diary.upsert(entry.toEntity())

    override suspend fun deleteEntry(id: String) = diary.delete(id)

    override suspend fun weight(date: String): WeightRecord? = weights.get(date)?.toDomain()

    override suspend fun weightsBetween(first: String, last: String) =
        weights.between(first, last).map { it.toDomain() }

    override suspend fun allWeights(): List<WeightRecord> = weights.all().map { it.toDomain() }

    override suspend fun putWeight(weight: WeightRecord) = weights.upsert(weight.toEntity())

    override suspend fun deleteWeight(date: String) = weights.delete(date)

    override suspend fun goalHistory(): List<GoalChange> = goals.all().map { it.toDomain() }

    override suspend fun goalsOn(date: String): List<GoalChange> = goals.on(date).map { it.toDomain() }

    override suspend fun putGoal(change: GoalChange) = goals.upsert(change.toEntity())

    override suspend fun deleteGoal(metric: NutrientMetric, date: String) = goals.delete(metric.key, date)

    override suspend fun replaceAll(data: BackupFile) {
        // Порядок очистки: дочерние таблицы раньше родительских. Вызывается внутри transaction().
        diary.clear()
        recipes.clearIngredients()
        recipes.clear()
        products.clear()
        weights.clear()
        goals.clear()
        products.upsertAll(data.products.map { it.toEntity() })
        recipes.upsertAll(data.recipes.map { it.toEntity() })
        recipes.upsertIngredients(data.recipes.flatMap { it.ingredientEntities() })
        diary.upsertAll(data.entries.map { it.toEntity() })
        weights.upsertAll(data.weights.map { it.toEntity() })
        goals.upsertAll(data.goalHistory.map { it.toEntity() })
    }

    override suspend fun <T> transaction(block: suspend () -> T): T = db.withTransaction { block() }
}

private fun ProductEntity.toDomain() =
    Product(id, name, kcal, protein, fat, carbs, archived, createdAt, updatedAt, lastUsedAt, packageGrams, TagColumn.decode(tags))

private fun Product.toEntity() =
    ProductEntity(id, name, kcal, protein, fat, carbs, archived, createdAt, updatedAt, lastUsedAt, packageGrams, TagColumn.encode(tags))

private fun RecipeEntity.toDomain(ingredients: List<RecipeIngredientEntity>) = Recipe(
    id = id,
    name = name,
    ingredients = ingredients.sortedBy { it.position }.map { RecipeIngredient(it.productId, it.grams) },
    cookedWeightGrams = cookedWeightGrams,
    archived = archived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastUsedAt = lastUsedAt,
    tags = TagColumn.decode(tags),
)

private fun Recipe.toEntity() = RecipeEntity(id, name, cookedWeightGrams, archived, createdAt, updatedAt, lastUsedAt, TagColumn.encode(tags))

private fun Recipe.ingredientEntities() =
    ingredients.mapIndexed { index, item -> RecipeIngredientEntity(id, index, item.productId, item.grams) }

private fun DiaryEntryEntity.toDomain() = DiaryEntry(
    id = id,
    date = date,
    manual = if (foodKind == ManualMeal.KIND) ManualMeal(manualKcal, manualProtein, manualFat, manualCarbs) else null,
    foodKind = if (foodKind == ManualMeal.KIND) null else requireNotNull(FoodKind.fromJson(foodKind)) { "Неизвестный тип позиции: $foodKind" },
    foodId = foodId,
    nameSnapshot = nameSnapshot,
    portionGrams = portionGrams,
    per100 = Nutrients(kcal100, protein100, fat100, carbs100),
    labelPer100 = Nutrients(labelKcal, labelProtein, labelFat, labelCarbs),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun DiaryEntry.toEntity() = DiaryEntryEntity(
    id = id,
    date = date,
    foodKind = foodKind?.json ?: ManualMeal.KIND,
    manualKcal = manual?.kcal,
    manualProtein = manual?.protein,
    manualFat = manual?.fat,
    manualCarbs = manual?.carbs,
    foodId = foodId,
    nameSnapshot = nameSnapshot,
    portionGrams = portionGrams,
    kcal100 = per100.kcal,
    protein100 = per100.protein,
    fat100 = per100.fat,
    carbs100 = per100.carbs,
    labelKcal = labelPer100.kcal,
    labelProtein = labelPer100.protein,
    labelFat = labelPer100.fat,
    labelCarbs = labelPer100.carbs,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun WeightEntity.toDomain() = WeightRecord(date, kg, updatedAt)

private fun WeightRecord.toEntity() = WeightEntity(date, kg, updatedAt)

private fun GoalChangeEntity.toDomain() = GoalChange(
    metric = NutrientMetric.entries.first { it.key == metric },
    date = date,
    condition = GoalCondition(GoalMode.entries.first { it.key == mode }, lower, upper),
)

private fun GoalChange.toEntity() =
    GoalChangeEntity(metric.key, date, condition.mode.key, condition.lower, condition.upper)

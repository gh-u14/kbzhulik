package app.kbzhulik.domain

/** Подмена [DiaryStore] для тестов. Транзакция откатывается, если блок бросил исключение. */
class InMemoryDiaryStore : DiaryStore {
    private data class State(
        val products: Map<String, Product>,
        val recipes: Map<String, Recipe>,
        val entries: Map<String, DiaryEntry>,
        val weights: Map<String, WeightRecord>,
        val goals: Map<Pair<NutrientMetric, String>, GoalChange>,
    )

    private var products = LinkedHashMap<String, Product>()
    private var recipes = LinkedHashMap<String, Recipe>()
    private var entries = LinkedHashMap<String, DiaryEntry>()
    private var weights = LinkedHashMap<String, WeightRecord>()

    private var goals = LinkedHashMap<Pair<NutrientMetric, String>, GoalChange>()

    /** Если задано, [replaceAll] бросает это исключение после очистки, но до вставки. */
    var failReplaceAfterClear: RuntimeException? = null

    override suspend fun products() = products.values.toList()
    override suspend fun product(id: String) = products[id]
    override suspend fun recipes() = recipes.values.toList()
    override suspend fun recipe(id: String) = recipes[id]
    override suspend fun putProduct(product: Product) {
        products[product.id] = product
    }

    override suspend fun putRecipe(recipe: Recipe) {
        recipes[recipe.id] = recipe
    }

    override suspend fun deleteProduct(id: String) {
        products.remove(id)
    }

    override suspend fun deleteRecipe(id: String) {
        recipes.remove(id)
    }

    override suspend fun setLastUsed(kind: FoodKind, id: String, at: Long) {
        if (kind == FoodKind.Product) products[id]?.let { products[id] = it.copy(lastUsedAt = at) }
        else recipes[id]?.let { recipes[id] = it.copy(lastUsedAt = at) }
    }

    override fun filledDates(first: String, last: String) = kotlinx.coroutines.flow.flow {
        emit((entries.values.map { it.date } + weights.keys).filter { it in first..last }.toSet())
    }

    override suspend fun entriesOn(date: String) =
        entries.values.filter { it.date == date }.sortedWith(compareBy({ it.createdAt }, { it.id }))

    override suspend fun entry(id: String) = entries[id]
    override suspend fun entriesBetween(first: String, last: String) =
        entries.values.filter { it.date in first..last }.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id }))

    override suspend fun allEntries() = entries.values.toList()

    override suspend fun lastPortionGrams(kind: FoodKind, foodId: String) =
        entriesOf(kind, foodId).maxWithOrNull(compareBy({ it.createdAt }, { it.id }))?.portionGrams

    override suspend fun entriesOf(kind: FoodKind, foodId: String) =
        entries.values.filter { it.foodKind == kind && it.foodId == foodId }
            .sortedWith(compareBy({ it.createdAt }, { it.id }))
    override suspend fun putEntry(entry: DiaryEntry) {
        entries[entry.id] = entry
    }

    override suspend fun deleteEntry(id: String) {
        entries.remove(id)
    }

    override suspend fun weight(date: String) = weights[date]
    override suspend fun weightsBetween(first: String, last: String) =
        weights.values.filter { it.date in first..last }.sortedBy { it.date }

    override suspend fun allWeights() = weights.values.toList()
    override suspend fun putWeight(weight: WeightRecord) {
        weights[weight.date] = weight
    }

    override suspend fun deleteWeight(date: String) {
        weights.remove(date)
    }

    override suspend fun goalHistory() = goals.values.toList()

    override suspend fun goalsOn(date: String) = goals.values.filter { it.date <= date }
        .groupBy { it.metric }.values.map { changes -> changes.maxBy { it.date } }

    override suspend fun putGoal(change: GoalChange) {
        goals[change.metric to change.date] = change
    }

    override suspend fun deleteGoal(metric: NutrientMetric, date: String) {
        goals.remove(metric to date)
    }

    override suspend fun replaceAll(data: BackupFile) {
        products.clear()
        recipes.clear()
        entries.clear()
        weights.clear()
        goals.clear()
        failReplaceAfterClear?.let { throw it }
        data.products.forEach { products[it.id] = it }
        data.recipes.forEach { recipes[it.id] = it }
        data.entries.forEach { entries[it.id] = it }
        data.weights.forEach { weights[it.date] = it }
        data.goalHistory.forEach { putGoal(it) }
    }

    override suspend fun <T> transaction(block: suspend () -> T): T {
        val before = State(products.toMap(), recipes.toMap(), entries.toMap(), weights.toMap(), goals.toMap())
        try {
            return block()
        } catch (error: Throwable) {
            products = LinkedHashMap(before.products)
            recipes = LinkedHashMap(before.recipes)
            entries = LinkedHashMap(before.entries)
            weights = LinkedHashMap(before.weights)
            goals = LinkedHashMap(before.goals)
            throw error
        }
    }
}

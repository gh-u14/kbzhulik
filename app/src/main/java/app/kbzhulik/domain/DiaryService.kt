package app.kbzhulik.domain

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

data class FoodSelection(
    val kind: FoodKind,
    val id: String,
    val name: String,
    val per100: Nutrients,
    val shareGrams: Double?,
    val details: RecipeDetails? = null,
)

data class ProductInput(
    val id: String? = null,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    /** `null` — масса упаковки не задана. */
    val packageGrams: Double? = null,
    val tags: List<String> = emptyList(),
)

data class RecipeInput(
    val id: String? = null,
    val name: String,
    val ingredients: List<RecipeIngredient>,
    val cookedWeightGrams: Double,
    val tags: List<String> = emptyList(),
)

/**
 * Операции над словарём, дневником, весом, целями и резервной копией.
 * Пока позиция есть в базе, день считается по ней, а не по запасному снимку.
 */
class DiaryService(
    private val store: DiaryStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    fun calendarMarks(month: YearMonth, today: String = DateKeys.today()) = store.calendarChanges().map {
        goalMarks(month.atDay(1)..month.atEndOfMonth(), today)
    }.distinctUntilChanged()

    internal suspend fun goalMarks(
        dates: ClosedRange<java.time.LocalDate>,
        today: String,
        metric: NutrientMetric? = null,
    ): Map<String, CalendarMark> {
        val first = DateKeys.format(dates.start)
        val last = DateKeys.format(dates.endInclusive)
        return store.transaction {
            val marks = store.weightsBetween(first, last).associateTo(mutableMapOf()) {
                it.date to CalendarMark.Unrated
            }
            val entries = store.entriesBetween(first, last)
            if (entries.isEmpty()) return@transaction marks
            val current = foodsFor(entries)
            val changes = store.goalHistory().filter { metric == null || it.metric == metric }.sortedBy { it.date }
            val goals = mutableMapOf<NutrientMetric, GoalCondition>()
            var index = 0
            for ((date, day) in entries.groupBy({ it.date }, current::present).toSortedMap()) {
                while (index < changes.size && changes[index].date <= date) {
                    val change = changes[index++]
                    goals[change.metric] = change.condition
                }
                marks[date] = GoalAssessment.calendarMark(goals, Nutrition.summarize(day), date < today)
            }
            marks
        }
    }

    private val ru: Locale = Locale.forLanguageTag("ru")
    private class ResolvedFood(val name: String, val per100: Nutrients)

    /** Словарь на момент чтения: по нему показывается день и обновляется запасной снимок. */
    private class Foods(
        val products: Map<String, Product>,
        val recipes: Map<String, Recipe>,
    ) {
        fun present(entry: DiaryEntry): DiaryEntry {
            val kind = entry.foodKind ?: return entry
            val name = when (kind) {
                FoodKind.Product -> products[entry.foodId]?.name
                FoodKind.Recipe -> recipes[entry.foodId]?.name
            }
            val per100 = when (kind) {
                FoodKind.Product -> products[entry.foodId]?.per100
                FoodKind.Recipe -> recipes[entry.foodId]?.let { Nutrition.recipePer100(it, products) }
            }
            return Nutrition.applySource(entry, name, per100)
        }
    }

    private suspend fun foods() = Foods(
        store.products().associateBy { it.id },
        store.recipes().associateBy { it.id },
    )

    private suspend fun writeSnapshots(entries: List<DiaryEntry>, foods: Foods) {
        for (entry in entries) {
            val shown = foods.present(entry)
            if (shown.nameSnapshot != entry.nameSnapshot || shown.per100 != entry.per100) {
                store.putEntry(shown)
            }
        }
    }

    /** Записи этого продукта и блюд, в состав которых он входит. */
    private suspend fun entriesTouching(productId: String, foods: Foods): List<DiaryEntry> {
        val result = ArrayList(store.entriesOf(FoodKind.Product, productId))
        for (recipe in foods.recipes.values) {
            if (recipe.ingredients.any { it.productId == productId }) {
                result += store.entriesOf(FoodKind.Recipe, recipe.id)
            }
        }
        return result
    }

    private fun assertPortion(grams: Double) {
        if (!grams.isFinite() || !(grams > 0)) throw DomainException(DomainError.InvalidPortion)
    }

    private fun assertName(name: String) {
        if (name.isBlank()) throw DomainException(DomainError.NameRequired)
    }

    /** После trim, без учёта регистра. Своя строка в проверку не входит, архив входит. */
    private fun sameName(left: String, right: String): Boolean =
        left.trim().lowercase(ru) == right.trim().lowercase(ru)

    private suspend fun assertProductNameFree(name: String, exceptId: String?) {
        val taken = store.products().any { it.id != exceptId && sameName(it.name, name) }
        if (taken) throw DomainException(DomainError.NameTaken)
    }

    private suspend fun assertRecipeNameFree(name: String, exceptId: String?) {
        val taken = store.recipes().any { it.id != exceptId && sameName(it.name, name) }
        if (taken) throw DomainException(DomainError.NameTaken)
    }

    private fun assertNutrient(value: Double) {
        if (!value.isFinite() || value < 0) throw DomainException(DomainError.InvalidNutrient)
    }

    private fun assertPackage(grams: Double?) {
        if (grams != null && (!grams.isFinite() || !(grams > 0.0))) throw DomainException(DomainError.InvalidPackageGrams)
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
            FoodSummary(
                FoodKind.Product,
                it.id,
                it.name,
                it.archived,
                it.lastUsedAt,
                it.per100,
                Nutrition.productShareGrams(it.packageGrams),
                it.packageGrams,
                it.tags,
            )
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
                tags = it.tags,
            )
        }
        return productSummaries + recipeSummaries
    }

    suspend fun getFoodSummary(kind: FoodKind, id: String): FoodSummary? =
        listFoodSummaries().firstOrNull { it.kind == kind && it.id == id }

    private suspend fun getRecipeDetails(id: String): RecipeDetails? {
        val recipe = store.recipe(id) ?: return null
        val ids = recipe.ingredients.mapTo(mutableSetOf()) { it.productId }
        return RecipeDetails(recipe, store.productsById(ids).associateBy { it.id })
    }

    suspend fun getProduct(id: String): Product? = store.product(id)

    suspend fun getRecipe(id: String): Recipe? = store.recipe(id)

    suspend fun saveProduct(input: ProductInput): String {
        assertName(input.name)
        assertNutrient(input.kcal)
        assertNutrient(input.protein)
        assertNutrient(input.fat)
        assertNutrient(input.carbs)
        assertPackage(input.packageGrams)
        val name = input.name.trim()
        val tags = Validation.normalizeTags(input.tags)
        val at = now()
        if (input.id != null) {
            val existing = store.product(input.id) ?: throw DomainException(DomainError.ProductNotFound)
            assertProductNameFree(name, existing.id)
            val updated = existing.copy(
                name = name,
                kcal = input.kcal,
                protein = input.protein,
                fat = input.fat,
                carbs = input.carbs,
                packageGrams = input.packageGrams,
                tags = tags,
                updatedAt = at,
            )
            store.transaction {
                store.putProduct(updated)
                val current = foods()
                writeSnapshots(entriesTouching(updated.id, current), current)
            }
            return existing.id
        }
        assertProductNameFree(name, null)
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
                packageGrams = input.packageGrams,
                tags = tags,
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
        val tags = Validation.normalizeTags(input.tags)
        val ingredients = input.ingredients.map { it.copy() }
        val at = now()
        if (input.id != null) {
            val existing = store.recipe(input.id) ?: throw DomainException(DomainError.RecipeNotFound)
            assertRecipeNameFree(name, existing.id)
            val updated = existing.copy(
                name = name,
                ingredients = ingredients,
                cookedWeightGrams = input.cookedWeightGrams,
                tags = tags,
                updatedAt = at,
            )
            store.transaction {
                store.putRecipe(updated)
                val current = foods()
                writeSnapshots(store.entriesOf(FoodKind.Recipe, updated.id), current)
            }
            return existing.id
        }
        assertRecipeNameFree(name, null)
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
                tags = tags,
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
     * Удаляет архивную позицию навсегда. Записи дневника не стирает:
     * дальше день показывает запасной снимок, совпадающий с последним сохранением позиции.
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

    internal fun localToday() = DateKeys.format(Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()).toLocalDate())

    /** Сравниваем только два фактических состояния одной правки, включая возврат из превышения. */
    internal suspend fun changeEntryAndCheckGoals(date: String, change: suspend () -> Unit): Boolean {
        if (date != localToday()) {
            change()
            return false
        }
        return changeTodayAndCheckGoals(date, change)
    }

    private suspend fun changeTodayAndCheckGoals(date: String, change: suspend () -> Unit): Boolean {
        return store.transaction {
            val goals = goalsOn(date).filterValues { it.mode != GoalMode.None }
            suspend fun met(): Set<NutrientMetric> {
                if (goals.isEmpty()) return emptySet()
                val entries = loadDay(date).entries
                if (entries.isEmpty()) return emptySet()
                val totals = Nutrition.summarize(entries)
                return goals.filter { (metric, condition) ->
                    GoalAssessment.status(condition, metric.valueIn(totals), hasFood = true, isCompletedDay = false) == GoalStatus.Met
                }.keys
            }
            val before = met()
            change()
            date == localToday() && met().any { it !in before }
        }
    }

    suspend fun loadStatistics(
        date: String,
        period: StatisticsPeriod,
        today: String = localToday(),
    ): DiaryStatistics {
        return loadStatistics(
            StatisticsSelection(period, DateKeys.parse(date) ?: throw DomainException(DomainError.InvalidDate)),
            today,
        )
    }

    suspend fun loadStatistics(
        selection: StatisticsSelection,
        today: String = localToday(),
    ): DiaryStatistics {
        val currentDate = DateKeys.parse(today) ?: throw DomainException(DomainError.InvalidDate)
        if (!selection.period.calendar && selection.dates.endInclusive > currentDate) {
            throw DomainException(DomainError.InvalidDate)
        }
        val window = StatisticsWindow(selection, currentDate)
        return store.transaction {
            val current = foods()
            val first = DateKeys.format(window.previous?.start ?: window.dates.start)
            val last = DateKeys.format(minOf(window.today, window.dates.endInclusive))
            val entries = store.entriesBetween(first, last).groupBy({ it.date }, current::present)
            val totals = entries.mapValues { Nutrition.summarize(it.value) }
            val weights = store.weightsBetween(DateKeys.format(window.weightStart), last)
            window.calculate(totals, weights, store.goalHistory(), entries) { id ->
                val recipe = current.recipes[id] ?: return@calculate emptyList()
                if (Nutrition.recipePer100(recipe, current.products) == null) return@calculate emptyList()
                recipe.ingredients.map { current.products.getValue(it.productId) }
            }
        }
    }

    internal suspend fun loadFoodStatistics(
        kind: FoodKind,
        id: String,
        selection: StatisticsSelection,
        today: String = localToday(),
    ): FoodStatisticsModes = store.transaction {
        val start = selection.dates.start
        val end = minOf(selection.dates.endInclusive, DateKeys.parse(today) ?: throw DomainException(DomainError.InvalidDate))
        val current = foods()
        val product = current.products[id].takeIf { kind == FoodKind.Product }
        val recipe = current.recipes[id].takeIf { kind == FoodKind.Recipe }
        val details = mutableMapOf<String, RecipeDetails>()
        val entries = if (end < start) emptyList() else store.entriesBetween(DateKeys.format(start), DateKeys.format(end))
        val direct = entries.filter { it.manual == null && it.foodKind == kind && it.foodId == id }
        val name = product?.name ?: recipe?.name ?: direct.firstOrNull()?.nameSnapshot
            ?: throw DomainException(DomainError.FoodNotFound)
        data class Sample(val date: String, val grams: Double, val per100: Nutrients)
        val portions = direct.map { Sample(it.date, it.portionGrams, current.present(it).per100) }.toMutableList()
        fun summarize(): FoodStatistics {
            val history = portions.groupBy { it.date }.toSortedMap(reverseOrder()).map { (date, values) ->
                val grams = values.sumOf { it.grams }
                val nutrients = Nutrition.sum(values.groupBy { it.per100 }.map { (per100, group) ->
                    Nutrition.portion(per100, group.sumOf { it.grams })
                })
                FoodDay(requireNotNull(DateKeys.parse(date)), values.size, grams, nutrients)
            }
            return FoodStatistics(name, start, (start..end).calendarDays().coerceAtLeast(0).toInt(), history)
        }
        val directStats = summarize()
        if (product != null) {
            for (entry in entries) {
                if (entry.foodKind != FoodKind.Recipe || entry.manual != null) continue
                val custom = entry.custom
                if (custom != null) {
                    val parts = custom.items.filter { it.productId == id }
                    if (parts.isNotEmpty()) {
                        val grams = parts.sumOf { it.grams } * (entry.portionGrams / custom.mass)
                        portions += Sample(entry.date, grams, parts.first().per100)
                    }
                    continue
                }
                val source = current.recipes[entry.foodId] ?: continue
                val composition = details.getOrPut(source.id) { RecipeDetails(source, current.products) }
                val grams = composition.productPortions(entry.portionGrams)[id] ?: continue
                portions += Sample(entry.date, grams, product.per100)
            }
        }
        if (portions.size == direct.size) FoodStatisticsModes(directStats)
        else FoodStatisticsModes(directStats, summarize())
    }

    suspend fun loadDay(date: String): DayData {
        val entries = store.entriesOn(date)
        val current = foodsFor(entries)
        return DayData(entries.map(current::present), store.weight(date))
    }

    private suspend fun foodsFor(entries: List<DiaryEntry>): Foods {
        if (entries.none { it.foodKind != null }) return Foods(emptyMap(), emptyMap())
        // Для страницы нужны только её позиции, включая архивные, и ингредиенты её блюд.
        fun ids(kind: FoodKind) = entries.mapNotNullTo(mutableSetOf()) {
            if (it.foodKind == kind) it.foodId else null
        }
        val recipeIds = ids(FoodKind.Recipe)
        val recipes = if (recipeIds.isEmpty()) emptyList() else store.recipesById(recipeIds)
        val productIds = ids(FoodKind.Product)
        for (recipe in recipes) recipe.ingredients.mapTo(productIds) { it.productId }
        val products = if (productIds.isEmpty()) emptyList() else store.productsById(productIds)
        return Foods(products.associateBy { it.id }, recipes.associateBy { it.id })
    }

    /** Загружаем словарь сразу для всех выбранных порций, включая дубли одной еды. */
    internal suspend fun entriesForRepeat(ids: List<String>): List<Pair<DiaryEntry, Double?>> {
        val date = ids.firstOrNull()?.let { store.entry(it)?.date } ?: throw DomainException(DomainError.EntryNotFound)
        val entries = store.entriesOn(date).associateBy { it.id }
        val selected = ids.distinct().map { entries[it] ?: throw DomainException(DomainError.EntryNotFound) }
        val foods = foodsFor(selected)
        return selected.map { entry ->
            val unit = when (entry.foodKind) {
                FoodKind.Product -> foods.products[entry.foodId]?.let { Nutrition.productShareGrams(it.packageGrams) }
                FoodKind.Recipe -> entry.custom?.unitGrams ?: foods.recipes[entry.foodId]?.cookedWeightGrams?.takeIf { it.isFinite() && it > 0 }
                null -> null
            }
            foods.present(entry) to unit
        }
    }

    suspend fun saveManual(
        date: String, meal: ManualMeal, name: String = "", grams: Double = 100.0, id: String? = null,
    ): DiaryEntry {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        require(meal.validFor(grams))
        val old = id?.let { store.entry(it) ?: throw DomainException(DomainError.EntryNotFound) }
        require(old == null || (old.manual != null && date == old.date))
        val at = now()
        val entry = DiaryEntry(
            id = id ?: newId(), date = date, foodKind = null, foodId = "",
            nameSnapshot = name.trim().ifEmpty { ManualMeal.DEFAULT_NAME },
            portionGrams = grams, per100 = Nutrition.scale(meal.total, 100 / grams),
            createdAt = old?.createdAt ?: at, updatedAt = at, manual = meal,
        )
        store.putEntry(entry)
        return entry
    }

    /** Ключ — ID записи, а не еды: один продукт может встретиться несколько раз. */
    internal suspend fun repeatToday(sourceDate: String, portions: Map<String, Double>): Boolean {
        require(portions.isNotEmpty())
        val date = localToday()
        return changeTodayAndCheckGoals(date) {
            val sources = loadDay(sourceDate).entries.filter { it.id in portions }
            if (sources.size != portions.size) throw DomainException(DomainError.EntryNotFound)
            // Дневник сортируется по createdAt, затем по случайному ID. Разделяем метки внутри пакета.
            val start = maxOf(now(), (store.entriesOn(date).maxOfOrNull { it.createdAt } ?: 0L) + 1)
            sources.forEachIndexed { index, source ->
                val grams = portions.getValue(source.id)
                assertPortion(grams)
                val at = start + index
                val per100 = source.manual?.let { meal ->
                    if (!meal.validFor(grams)) throw DomainException(DomainError.InvalidPortion)
                    Nutrition.scale(meal.total, 100 / grams)
                } ?: source.per100
                store.putEntry(
                    source.copy(
                        id = newId(), date = date, portionGrams = grams, per100 = per100,
                        labelPer100 = per100, createdAt = at, updatedAt = at,
                    ),
                )
                source.foodKind?.let { touch(it, source.foodId, at) }
            }
        }
    }

    suspend fun getEntry(id: String): DiaryEntry? = entryForEdit(id).first

    internal suspend fun entryForEdit(id: String): Pair<DiaryEntry?, FoodSelection?> {
        val entry = store.entry(id) ?: return null to null
        val kind = entry.foodKind ?: return entry to null
        val food = entryFood(kind, entry.foodId, entry)
        return Nutrition.applySource(entry, food?.name, food?.per100) to food
    }

    internal suspend fun lastPortionGrams(kind: FoodKind, id: String): Double? =
        store.lastPortionGrams(kind, id)

    internal suspend fun entryFood(kind: FoodKind, id: String, fallback: DiaryEntry? = null): FoodSelection? {
        when (kind) {
            FoodKind.Product -> store.product(id)?.let {
                return FoodSelection(kind, id, it.name, it.per100, Nutrition.productShareGrams(it.packageGrams))
            }
            FoodKind.Recipe -> getRecipeDetails(id)?.let { details ->
                val recipe = details.recipe
                val per100 = details.per100 ?: fallback?.per100 ?: return null
                val unit = recipe.cookedWeightGrams.takeIf { it.isFinite() && it > 0 }
                return FoodSelection(kind, id, recipe.name, per100, unit, details)
            }
        }
        return fallback?.let { FoodSelection(kind, id, it.nameSnapshot, it.per100, null) }
    }

    /** Записывает порцию, запасной снимок текущих КБЖУ и `lastUsedAt` одной транзакцией. Архивную позицию нельзя. */
    suspend fun addEntry(date: String, kind: FoodKind, foodId: String, portionGrams: Double, custom: CustomPortion? = null): DiaryEntry {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        assertPortion(portionGrams)
        require(custom == null || (kind == FoodKind.Recipe && custom.changed))
        val snapshot = resolveFood(kind, foodId, allowArchived = false)
        val at = now()
        val entry = DiaryEntry(
            id = newId(),
            date = date,
            foodKind = kind,
            foodId = foodId,
            nameSnapshot = snapshot.name,
            portionGrams = portionGrams,
            custom = custom,
            per100 = custom?.per100 ?: snapshot.per100,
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
     * Меняет массу порции. Без [food] запись остаётся на той же позиции:
     * расчёт и запасной снимок берутся из текущего словаря, если позиция ещё есть.
     * Явный выбор перепривязывает запись, и дальше она следует уже новой позиции.
     */
    suspend fun updateEntry(id: String, portionGrams: Double, food: FoodRef? = null) {
        saveEntry(id, portionGrams, food, null, keepComposition = food == null)
    }

    internal suspend fun saveEntry(
        id: String, portionGrams: Double, food: FoodRef?, custom: CustomPortion?, keepComposition: Boolean = false,
    ) {
        val existing = store.entry(id) ?: throw DomainException(DomainError.EntryNotFound)
        existing.manual?.let {
            require(food == null)
            saveManual(existing.date, it, existing.nameSnapshot, portionGrams, id)
            return
        }
        assertPortion(portionGrams)
        val at = now()
        require(custom == null || custom.changed)
        if (!keepComposition && (custom != null || existing.custom != null) && food == null) {
            require(existing.foodKind == FoodKind.Recipe)
            val per100 = custom?.per100 ?: resolveFood(FoodKind.Recipe, existing.foodId, allowArchived = true).per100
            store.putEntry(existing.copy(
                portionGrams = portionGrams, custom = custom, per100 = per100, labelPer100 = per100, updatedAt = at,
            ))
            return
        }
        if (food != null) {
            require(custom == null || food.kind == FoodKind.Recipe)
            val snapshot = resolveFood(food.kind, food.id, allowArchived = false)
            store.transaction {
                store.putEntry(
                    existing.copy(
                        portionGrams = portionGrams,
                        foodKind = food.kind,
                        foodId = food.id,
                        nameSnapshot = snapshot.name,
                        custom = custom,
                        per100 = custom?.per100 ?: snapshot.per100,
                        labelPer100 = custom?.per100 ?: snapshot.per100,
                        updatedAt = at,
                    ),
                )
                touch(food.kind, food.id, at)
            }
            return
        }
        val shown = foods().present(existing)
        store.putEntry(shown.copy(portionGrams = portionGrams, updatedAt = at))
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

    // ---------- цели ----------

    /** Последние изменения на указанную дату, включая явное отключение. */
    suspend fun goalsOn(date: String): Map<NutrientMetric, GoalCondition> {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        return store.goalsOn(date).associate { it.metric to it.condition }
    }

    /** Условие действует с выбранной даты до следующего изменения этого показателя. */
    suspend fun setGoal(
        metric: NutrientMetric,
        condition: GoalCondition,
        date: String = localToday(),
    ) {
        if (!DateKeys.isValid(date)) throw DomainException(DomainError.InvalidDate)
        if (!condition.isValid()) throw DomainException(DomainError.InvalidGoal)
        store.transaction {
            val existing = store.goalHistory().filter { it.metric == metric }
            // Старые версии могли записывать одинаковые условия несколько дней подряд.
            val periods = existing.mergeGoalPeriods().filterNot { it.date == date }
            val change = GoalChange(metric, date, condition)
            val updated = (periods + change).mergeGoalPeriods().associateBy { it.date }
            for (row in existing) {
                if (row.date !in updated) store.deleteGoal(metric, row.date)
            }
            if (updated[date] == change && change !in existing) store.putGoal(change)
        }
    }

    // ---------- резервная копия ----------

    /** В файл пишется то, что день показывает сейчас: словарь, если позиция есть, иначе снимок. */
    suspend fun exportBackup(at: Instant = Instant.ofEpochMilli(now())): BackupFile = store.transaction {
        val products = store.products()
        val recipes = store.recipes()
        val current = Foods(products.associateBy { it.id }, recipes.associateBy { it.id })
        Backup.create(
            products = products,
            recipes = recipes,
            entries = store.allEntries().map(current::present),
            weights = store.allWeights(),
            exportedAt = at,
            goalHistory = store.goalHistory().mergeGoalPeriods(),
        )
    }

    /** Заменяет все данные одной транзакцией. Ошибка внутри оставляет прежние строки. */
    suspend fun importBackup(data: BackupFile) {
        if (!Backup.supportsVersion(data.formatVersion) ||
            (data.formatVersion == 1 && data.goalHistory.isNotEmpty()) ||
            data.goalHistory.any { !DateKeys.isValid(it.date) || !it.condition.isValid() } ||
            data.goalHistory.distinctBy { it.metric to it.date }.size != data.goalHistory.size
        ) throw DomainException(DomainError.BackupInvalid)
        store.transaction { store.replaceAll(data.copy(goalHistory = data.goalHistory.mergeGoalPeriods())) }
    }
}

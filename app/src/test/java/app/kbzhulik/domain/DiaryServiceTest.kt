package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class DiaryServiceTest {
    private val store = InMemoryDiaryStore()
    private var clock = 1_000L
    private var counter = 0
    private val service = DiaryService(store, now = { clock++ }, newId = { "id-${++counter}" })

    private suspend fun oatmealPorridge(): Pair<String, String> {
        val oatmeal = service.saveProduct(ProductInput(name = "Овсянка", kcal = 370.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val water = service.saveProduct(ProductInput(name = "Вода", kcal = 0.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val porridge = service.saveRecipe(
            RecipeInput(
                name = "Каша",
                ingredients = listOf(RecipeIngredient(oatmeal, 80.0), RecipeIngredient(water, 220.0)),
                cookedWeightGrams = 250.0,
            ),
        )
        return oatmeal to porridge
    }

    @Test
    fun `контрольный пример - снимок порции переживает правку словаря`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        assertEquals("148", Format.kcal(Nutrition.entry(entry).kcal))

        // Меняем калорийность овсянки в словаре.
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val stored = assertNotNull(service.getEntry(entry.id))
        assertEquals("148", Format.kcal(Nutrition.entry(stored).kcal))

        // Меняем только массу: расчёт идёт по снимку, а не по новому значению овсянки.
        service.updateEntry(entry.id, 250.0)
        val resized = assertNotNull(service.getEntry(entry.id))
        assertEquals("296", Format.kcal(Nutrition.entry(resized).kcal))
        assertEquals(entry.per100, resized.per100)

        // Новые порции блюда считаются по новому значению продукта.
        val fresh = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        assertEquals("160", Format.kcal(Nutrition.entry(fresh).kcal))
    }

    @Test
    fun `явный выбор другой позиции создаёт новый снимок`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.updateEntry(entry.id, 100.0, FoodRef(FoodKind.Product, oatmeal))
        val changed = assertNotNull(service.getEntry(entry.id))
        assertEquals(FoodKind.Product, changed.foodKind)
        assertEquals(oatmeal, changed.foodId)
        assertEquals("Овсянка", changed.nameSnapshot)
        assertEquals(370.0, changed.per100.kcal)
    }

    @Test
    fun `добавление записи обновляет lastUsedAt`() = runTest {
        val (oatmeal, _) = oatmealPorridge()
        assertNull(service.getProduct(oatmeal)?.lastUsedAt)
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 50.0)
        assertNotNull(service.getProduct(oatmeal)?.lastUsedAt)
    }

    @Test
    fun `сценарий из пустого дневника - продукт и порция именно за вчера`() = runTest {
        val yesterday = "2026-12-01"
        assertEquals(0, service.loadDay(yesterday).entries.size)
        val id = service.saveProduct(ProductInput(name = "Яблоко", kcal = 52.0, protein = 0.3, fat = 0.2, carbs = 14.0))
        service.addEntry(yesterday, FoodKind.Product, id, 150.0)

        assertEquals(1, service.loadDay(yesterday).entries.size)
        assertEquals(0, service.loadDay("2026-12-02").entries.size)
        assertEquals(78.0, Nutrition.summarize(service.loadDay(yesterday).entries).kcal, 1e-9)
    }

    @Test
    fun `вес сохраняется, меняется и очищается, не трогая еду`() = runTest {
        val yesterday = "2026-12-01"
        val id = service.saveProduct(ProductInput(name = "Яблоко", kcal = 52.0, protein = 0.3, fat = 0.2, carbs = 14.0))
        service.addEntry(yesterday, FoodKind.Product, id, 150.0)

        service.setWeight(yesterday, 70.5)
        assertEquals(70.5, service.loadDay(yesterday).weight?.kg)
        service.setWeight(yesterday, 70.0)
        assertEquals(70.0, service.loadDay(yesterday).weight?.kg)
        assertNull(service.loadDay("2026-12-02").weight)

        service.setWeight(yesterday, null)
        assertNull(service.loadDay(yesterday).weight)
        assertEquals(1, service.loadDay(yesterday).entries.size)
    }

    @Test
    fun `вес должен быть больше нуля, дата корректной`() = runTest {
        assertEquals(DomainError.InvalidWeight, assertFailsWith<DomainException> { service.setWeight("2026-12-01", 0.0) }.error)
        assertEquals(DomainError.InvalidWeight, assertFailsWith<DomainException> { service.setWeight("2026-12-01", Double.NaN) }.error)
        assertEquals(DomainError.InvalidDate, assertFailsWith<DomainException> { service.setWeight("вчера", 70.0) }.error)
    }

    @Test
    fun `архивная позиция недоступна для новых записей, но история и рецепты работают`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)
        service.archiveFood(FoodKind.Product, oatmeal)

        assertEquals(
            DomainError.ProductUnavailable,
            assertFailsWith<DomainException> { service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0) }.error,
        )
        assertEquals(370.0, assertNotNull(service.getEntry(entry.id)).per100.kcal)
        // Рецепт с архивным продуктом продолжает считаться.
        val summary = assertNotNull(service.getFoodSummary(FoodKind.Recipe, porridge))
        assertEquals(118.4, assertNotNull(summary.per100).kcal, 1e-9)
        assertEquals(250.0, summary.shareGrams, 1e-9)
        val product = assertNotNull(service.getFoodSummary(FoodKind.Product, oatmeal))
        assertEquals(true, product.archived)
        assertEquals(100.0, product.shareGrams, 1e-9)
    }

    @Test
    fun `архивное блюдо недоступно для новых записей`() = runTest {
        val (_, porridge) = oatmealPorridge()
        service.archiveFood(FoodKind.Recipe, porridge)
        assertEquals(
            DomainError.RecipeUnavailable,
            assertFailsWith<DomainException> { service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 100.0) }.error,
        )
    }

    @Test
    fun `некорректные порция и дата отклоняются, запись не создаётся`() = runTest {
        val (oatmeal, _) = oatmealPorridge()
        assertEquals(DomainError.InvalidPortion, assertFailsWith<DomainException> { service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 0.0) }.error)
        assertEquals(DomainError.InvalidDate, assertFailsWith<DomainException> { service.addEntry("2026-02-30", FoodKind.Product, oatmeal, 10.0) }.error)
        assertEquals(0, service.loadDay("2026-12-02").entries.size)
    }

    @Test
    fun `удаление записи`() = runTest {
        val (oatmeal, _) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)
        service.deleteEntry(entry.id)
        assertEquals(0, service.loadDay("2026-12-02").entries.size)
    }

    @Test
    fun `рецепт требует ингредиенты, существующий продукт и положительные массы`() = runTest {
        val id = service.saveProduct(ProductInput(name = "Рис", kcal = 130.0, protein = 2.7, fat = 0.3, carbs = 28.0))
        fun input(ingredients: List<RecipeIngredient>, cooked: Double = 100.0) = RecipeInput(name = "Плов", ingredients = ingredients, cookedWeightGrams = cooked)
        assertEquals(DomainError.NeedIngredient, assertFailsWith<DomainException> { service.saveRecipe(input(emptyList())) }.error)
        assertEquals(
            DomainError.UnknownIngredientProduct,
            assertFailsWith<DomainException> { service.saveRecipe(input(listOf(RecipeIngredient("nope", 10.0)))) }.error,
        )
        assertEquals(
            DomainError.InvalidIngredientWeight,
            assertFailsWith<DomainException> { service.saveRecipe(input(listOf(RecipeIngredient(id, 0.0)))) }.error,
        )
        assertEquals(
            DomainError.InvalidCookedWeight,
            assertFailsWith<DomainException> { service.saveRecipe(input(listOf(RecipeIngredient(id, 10.0)), cooked = 0.0)) }.error,
        )
    }

    @Test
    fun `продукт требует название и неотрицательные значения`() = runTest {
        assertEquals(DomainError.NameRequired, assertFailsWith<DomainException> { service.saveProduct(ProductInput(name = " ", kcal = 1.0, protein = 0.0, fat = 0.0, carbs = 0.0)) }.error)
        assertEquals(DomainError.InvalidNutrient, assertFailsWith<DomainException> { service.saveProduct(ProductInput(name = "x", kcal = -1.0, protein = 0.0, fat = 0.0, carbs = 0.0)) }.error)
        assertEquals(DomainError.ProductNotFound, assertFailsWith<DomainException> { service.saveProduct(ProductInput(id = "nope", name = "x", kcal = 1.0, protein = 0.0, fat = 0.0, carbs = 0.0)) }.error)
    }

    @Test
    fun `экспорт и импорт сохраняют рецепты, историю и вес`() = runTest {
        val (_, porridge) = oatmealPorridge()
        service.addEntry("2026-12-01", FoodKind.Recipe, porridge, 125.0)
        service.setWeight("2026-12-01", 70.5)
        val exported = service.exportBackup()
        val json = Backup.toJson(exported)

        val other = InMemoryDiaryStore()
        val target = DiaryService(other)
        val parsed = Backup.parse(json) as BackupReadResult.Ok
        target.importBackup(parsed.data)

        assertEquals(exported.products, target.exportBackup().products)
        assertEquals(exported.recipes, target.exportBackup().recipes)
        assertEquals(exported.entries, target.exportBackup().entries)
        assertEquals(exported.weights, target.exportBackup().weights)
        assertEquals(70.5, target.loadDay("2026-12-01").weight?.kg)
    }

    @Test
    fun `сбой посреди импорта оставляет прежние данные`() = runTest {
        val (oatmeal, _) = oatmealPorridge()
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)
        service.setWeight("2026-12-02", 71.0)
        val before = service.exportBackup()

        val incoming = BackupFile(1, "2026-12-02T00:00:00Z", emptyList(), emptyList(), emptyList(), emptyList())
        store.failReplaceAfterClear = IllegalStateException("диск")
        assertFailsWith<IllegalStateException> { service.importBackup(incoming) }

        val after = service.exportBackup()
        assertEquals(before.products, after.products)
        assertEquals(before.recipes, after.recipes)
        assertEquals(before.entries, after.entries)
        assertEquals(before.weights, after.weights)
    }

    @Test
    fun `повреждённый файл не доходит до базы`() = runTest {
        val (oatmeal, _) = oatmealPorridge()
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)
        val before = service.exportBackup()
        // Проверка выполняется до записи: результат Failed не содержит данных для импорта.
        assertEquals(true, Backup.parse("{не json") is BackupReadResult.Failed)
        assertEquals(before.entries, service.exportBackup().entries)
    }

    @Test
    fun `импорт полностью заменяет данные`() = runTest {
        oatmealPorridge()
        val empty = BackupFile(1, "2026-12-02T00:00:00Z", emptyList(), emptyList(), emptyList(), emptyList())
        service.importBackup(empty)
        assertEquals(0, service.listFoodSummaries().size)
    }

    @Test
    fun `список позиций содержит продукты и блюда, КБЖУ блюда считается`() = runTest {
        oatmealPorridge()
        val foods = service.listFoodSummaries()
        assertEquals(3, foods.size)
        assertEquals(2, foods.count { it.kind == FoodKind.Product })
        assertNotNull(foods.first { it.kind == FoodKind.Recipe }.per100)
    }

    @Test
    fun `восстановление возвращает позицию в словарь`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        service.archiveFood(FoodKind.Product, oatmeal)
        service.archiveFood(FoodKind.Recipe, porridge)
        service.restoreFood(FoodKind.Product, oatmeal)
        service.restoreFood(FoodKind.Recipe, porridge)
        assertEquals(false, assertNotNull(service.getProduct(oatmeal)).archived)
        assertEquals(false, assertNotNull(service.getRecipe(porridge)).archived)
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 50.0)
        assertEquals(
            DomainError.FoodNotFound,
            assertFailsWith<DomainException> { service.restoreFood(FoodKind.Product, "нет") }.error,
        )
    }

    @Test
    fun `удаление из архива не трогает дневник и не рвёт рецепт`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val productEntry = service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 40.0)
        val recipeEntry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)

        assertEquals(
            DomainError.FoodNotFound,
            assertFailsWith<DomainException> { service.deleteFood(FoodKind.Product, oatmeal) }.error,
        )

        service.archiveFood(FoodKind.Product, oatmeal)
        assertEquals(
            DomainError.ProductInUse,
            assertFailsWith<DomainException> { service.deleteFood(FoodKind.Product, oatmeal) }.error,
        )
        assertNotNull(service.getProduct(oatmeal))

        service.archiveFood(FoodKind.Recipe, porridge)
        service.deleteFood(FoodKind.Recipe, porridge)
        assertNull(service.getRecipe(porridge))
        assertEquals(125.0, assertNotNull(service.getEntry(recipeEntry.id)).portionGrams)

        service.deleteFood(FoodKind.Product, oatmeal)
        assertNull(service.getProduct(oatmeal))
        assertEquals(40.0, assertNotNull(service.getEntry(productEntry.id)).portionGrams)
        assertEquals(
            DomainError.FoodNotFound,
            assertFailsWith<DomainException> { service.deleteFood(FoodKind.Product, oatmeal) }.error,
        )
    }
}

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

    private suspend fun oatmealPorridge(kcal: Double = 370.0): Pair<String, String> {
        val oatmeal = service.saveProduct(ProductInput(name = "Овсянка", kcal = kcal, protein = 13.0, fat = 7.0, carbs = 62.0))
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
    fun `контрольный пример - правка овсянки меняет порцию каши`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        assertEquals("148", Format.kcal(Nutrition.entry(entry).kcal))
        assertEquals("5,2", Format.macro(Nutrition.entry(entry).protein))
        assertEquals("2,8", Format.macro(Nutrition.entry(entry).fat))
        assertEquals("24,8", Format.macro(Nutrition.entry(entry).carbs))

        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val stored = assertNotNull(service.getEntry(entry.id))
        assertEquals(125.0, stored.portionGrams)
        assertEquals("160", Format.kcal(Nutrition.entry(stored).kcal))
        assertEquals("5,2", Format.macro(Nutrition.entry(stored).protein))
        assertEquals("2,8", Format.macro(Nutrition.entry(stored).fat))
        assertEquals("24,8", Format.macro(Nutrition.entry(stored).carbs))

        service.updateEntry(entry.id, 250.0)
        val resized = assertNotNull(service.getEntry(entry.id))
        assertEquals(250.0, resized.portionGrams)
        assertEquals("320", Format.kcal(Nutrition.entry(resized).kcal))

        val fresh = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        assertEquals("160", Format.kcal(Nutrition.entry(fresh).kcal))
        assertEquals(480.0, Nutrition.summarize(service.loadDay("2026-12-02").entries).kcal, 1e-9)
    }

    @Test
    fun `правка блюда меняет добавленную порцию и не трогает чужую`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val recipe = assertNotNull(service.getRecipe(porridge))
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        val direct = service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)

        service.saveRecipe(
            RecipeInput(
                id = porridge,
                name = "Овсяная каша",
                ingredients = recipe.ingredients,
                cookedWeightGrams = 200.0,
            ),
        )

        val shown = assertNotNull(service.getEntry(entry.id))
        assertEquals("Овсяная каша", shown.nameSnapshot)
        assertEquals(125.0, shown.portionGrams)
        assertEquals("185", Format.kcal(Nutrition.entry(shown).kcal))
        val untouched = assertNotNull(service.getEntry(direct.id))
        assertEquals("Овсянка", untouched.nameSnapshot)
        assertEquals(100.0, untouched.portionGrams)
        assertEquals(370.0, Nutrition.entry(untouched).kcal, 1e-9)
    }

    @Test
    fun `правка продукта меняет его порции и не трогает чужую`() = runTest {
        val apple = service.saveProduct(ProductInput(name = "Яблоко", kcal = 52.0, protein = 0.3, fat = 0.2, carbs = 14.0))
        val rice = service.saveProduct(ProductInput(name = "Рис", kcal = 130.0, protein = 2.7, fat = 0.3, carbs = 28.0))
        val first = service.addEntry("2026-12-01", FoodKind.Product, apple, 150.0)
        val second = service.addEntry("2026-12-02", FoodKind.Product, apple, 50.0)
        val neighbor = service.addEntry("2026-12-02", FoodKind.Product, rice, 100.0)
        assertEquals(78.0, Nutrition.entry(first).kcal, 1e-9)

        service.saveProduct(ProductInput(id = apple, name = "Яблоко зелёное", kcal = 60.0, protein = 0.3, fat = 0.2, carbs = 14.0))

        val updated = assertNotNull(service.getEntry(first.id))
        assertEquals("Яблоко зелёное", updated.nameSnapshot)
        assertEquals(150.0, updated.portionGrams)
        assertEquals(90.0, Nutrition.entry(updated).kcal, 1e-9)
        val otherDay = assertNotNull(service.getEntry(second.id))
        assertEquals("Яблоко зелёное", otherDay.nameSnapshot)
        assertEquals(50.0, otherDay.portionGrams)
        assertEquals(30.0, Nutrition.entry(otherDay).kcal, 1e-9)
        val untouched = assertNotNull(service.getEntry(neighbor.id))
        assertEquals("Рис", untouched.nameSnapshot)
        assertEquals(100.0, untouched.portionGrams)
        assertEquals(130.0, Nutrition.entry(untouched).kcal, 1e-9)
    }

    @Test
    fun `запись архивной позиции следует правке, новая порция отклоняется`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        service.archiveFood(FoodKind.Recipe, porridge)

        assertEquals("160", Format.kcal(Nutrition.entry(assertNotNull(service.getEntry(entry.id))).kcal))
        assertEquals(
            DomainError.RecipeUnavailable,
            assertFailsWith<DomainException> { service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0) }.error,
        )

        service.restoreFood(FoodKind.Recipe, porridge)
        val recipe = assertNotNull(service.getRecipe(porridge))
        service.saveRecipe(
            RecipeInput(id = porridge, name = "Новая каша", ingredients = recipe.ingredients, cookedWeightGrams = recipe.cookedWeightGrams),
        )
        val restored = assertNotNull(service.getEntry(entry.id))
        assertEquals("Новая каша", restored.nameSnapshot)
        assertEquals(125.0, restored.portionGrams)
        assertEquals("160", Format.kcal(Nutrition.entry(restored).kcal))
    }

    @Test
    fun `удаление блюда из архива не откатывает КБЖУ к моменту добавления`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val recipe = assertNotNull(service.getRecipe(porridge))
        service.saveRecipe(
            RecipeInput(id = porridge, name = "Овсяная каша", ingredients = recipe.ingredients, cookedWeightGrams = recipe.cookedWeightGrams),
        )
        service.archiveFood(FoodKind.Recipe, porridge)
        service.deleteFood(FoodKind.Recipe, porridge)

        assertNull(service.getRecipe(porridge))
        val kept = assertNotNull(service.getEntry(entry.id))
        assertEquals("Овсяная каша", kept.nameSnapshot)
        assertEquals(125.0, kept.portionGrams)
        assertEquals("160", Format.kcal(Nutrition.entry(kept).kcal))
    }

    @Test
    fun `явный выбор другой позиции дальше следует уже ей`() = runTest {
        val (oatmeal, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.updateEntry(entry.id, 100.0, FoodRef(FoodKind.Product, oatmeal))
        val changed = assertNotNull(service.getEntry(entry.id))
        assertEquals(FoodKind.Product, changed.foodKind)
        assertEquals(oatmeal, changed.foodId)
        assertEquals("Овсянка", changed.nameSnapshot)
        assertEquals(370.0, changed.per100.kcal)

        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка крупная", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val recipe = assertNotNull(service.getRecipe(porridge))
        service.saveRecipe(
            RecipeInput(id = porridge, name = "Другая каша", ingredients = recipe.ingredients, cookedWeightGrams = recipe.cookedWeightGrams),
        )
        val followed = assertNotNull(service.getEntry(entry.id))
        assertEquals(FoodKind.Product, followed.foodKind)
        assertEquals("Овсянка крупная", followed.nameSnapshot)
        assertEquals(100.0, followed.portionGrams)
        assertEquals(400.0, Nutrition.entry(followed).kcal, 1e-9)
    }

    @Test
    fun `импорт старого снимка показывает словарь, смена массы обновляет запас`() = runTest {
        val oatmeal = Product("p1", "Овсянка", 370.0, 13.0, 7.0, 62.0, archived = false, createdAt = 1, updatedAt = 1, lastUsedAt = null)
        val water = Product("p2", "Вода", 0.0, 0.0, 0.0, 0.0, archived = false, createdAt = 1, updatedAt = 1, lastUsedAt = null)
        val recipe = Recipe(
            "r1",
            "Каша",
            listOf(RecipeIngredient("p1", 80.0), RecipeIngredient("p2", 220.0)),
            cookedWeightGrams = 250.0,
            archived = false,
            createdAt = 1,
            updatedAt = 1,
            lastUsedAt = null,
        )
        val stale = DiaryEntry(
            id = "e1",
            date = "2026-12-02",
            foodKind = FoodKind.Recipe,
            foodId = "r1",
            nameSnapshot = "Каша",
            portionGrams = 125.0,
            per100 = Nutrients(50.0, 1.0, 1.0, 1.0),
            createdAt = 5,
            updatedAt = 5,
        )
        service.importBackup(BackupFile(1, "2026-12-02T00:00:00Z", listOf(oatmeal, water), listOf(recipe), listOf(stale), emptyList()))

        assertEquals("148", Format.kcal(Nutrition.entry(assertNotNull(service.getEntry("e1"))).kcal))
        service.updateEntry("e1", 250.0)
        assertEquals("296", Format.kcal(Nutrition.entry(assertNotNull(service.getEntry("e1"))).kcal))

        service.archiveFood(FoodKind.Recipe, "r1")
        service.deleteFood(FoodKind.Recipe, "r1")
        val kept = assertNotNull(service.getEntry("e1"))
        assertEquals(118.4, kept.per100.kcal, 1e-9)
        assertEquals("296", Format.kcal(Nutrition.entry(kept).kcal))
    }

    @Test
    fun `несчитаемое блюдо оставляет имя блюда и КБЖУ снимка`() = runTest {
        val (_, porridge) = oatmealPorridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        val broken = assertNotNull(service.getRecipe(porridge)).copy(
            name = "Каша новая",
            ingredients = listOf(RecipeIngredient("missing", 80.0)),
        )
        store.putRecipe(broken)

        val shown = assertNotNull(service.getEntry(entry.id))
        assertEquals("Каша новая", shown.nameSnapshot)
        assertEquals(125.0, shown.portionGrams)
        assertEquals("148", Format.kcal(Nutrition.entry(shown).kcal))
        assertEquals(1, service.loadDay("2026-12-02").entries.size)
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

    @Test
    fun `половина упаковки 330 г — это 165 г, без массы 50 процентов — 50 г`() = runTest {
        val cottage = service.saveProduct(
            ProductInput(name = "Творог", kcal = 100.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = 330.0),
        )
        val summary = assertNotNull(service.getFoodSummary(FoodKind.Product, cottage))
        assertEquals(330.0, summary.shareGrams, 1e-9)
        assertEquals(330.0, assertNotNull(summary.packageGrams), 1e-9)
        val grams = Nutrition.gramsForPercent(50.0, summary.shareGrams)
        assertEquals(165.0, grams, 1e-9)
        val entry = service.addEntry("2026-12-02", FoodKind.Product, cottage, grams)
        val shown = assertNotNull(service.getEntry(entry.id))
        assertEquals(165.0, shown.portionGrams, 1e-9)
        val portion = Nutrition.entry(shown)
        assertEquals(100.0 * 1.65, portion.kcal, 1e-9)
        assertEquals(18.0 * 1.65, portion.protein, 1e-9)
        assertEquals(5.0 * 1.65, portion.fat, 1e-9)
        assertEquals(3.0 * 1.65, portion.carbs, 1e-9)

        val rice = service.saveProduct(ProductInput(name = "Рис", kcal = 130.0, protein = 2.7, fat = 0.3, carbs = 28.0))
        val plain = assertNotNull(service.getFoodSummary(FoodKind.Product, rice))
        assertNull(service.getProduct(rice)?.packageGrams)
        assertNull(plain.packageGrams)
        assertEquals(100.0, plain.shareGrams, 1e-9)
        assertEquals(50.0, Nutrition.gramsForPercent(50.0, plain.shareGrams), 1e-9)
    }

    @Test
    fun `пустая масса упаковки не задана, ноль и минус не затирают продукт`() = runTest {
        val id = service.saveProduct(ProductInput(name = "Творог", kcal = 100.0, protein = 1.0, fat = 1.0, carbs = 1.0))
        assertNull(service.getProduct(id)?.packageGrams)
        service.saveProduct(ProductInput(id = id, name = "Творог", kcal = 100.0, protein = 1.0, fat = 1.0, carbs = 1.0, packageGrams = 330.0))
        assertEquals(330.0, service.getProduct(id)?.packageGrams)

        for (bad in listOf(0.0, -1.0, Double.NaN)) {
            assertEquals(
                DomainError.InvalidPackageGrams,
                assertFailsWith<DomainException> {
                    service.saveProduct(ProductInput(id = id, name = "Другое", kcal = 50.0, protein = 1.0, fat = 1.0, carbs = 1.0, packageGrams = bad))
                }.error,
            )
            val kept = assertNotNull(service.getProduct(id))
            assertEquals("Творог", kept.name)
            assertEquals(100.0, kept.kcal, 1e-9)
            assertEquals(330.0, kept.packageGrams)
        }

        service.saveProduct(ProductInput(id = id, name = "Творог", kcal = 100.0, protein = 1.0, fat = 1.0, carbs = 1.0, packageGrams = null))
        assertNull(service.getProduct(id)?.packageGrams)
    }

    @Test
    fun `смена массы упаковки не меняет граммы уже лежащей порции`() = runTest {
        val id = service.saveProduct(
            ProductInput(name = "Творог", kcal = 100.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = 330.0),
        )
        val entry = service.addEntry("2026-12-02", FoodKind.Product, id, 165.0)
        service.saveProduct(ProductInput(id = id, name = "Творог", kcal = 100.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = 200.0))
        val shown = assertNotNull(service.getEntry(entry.id))
        assertEquals(165.0, shown.portionGrams, 1e-9)
        assertEquals(100.0, shown.per100.kcal, 1e-9)
        val unit = assertNotNull(service.getFoodSummary(FoodKind.Product, id)).shareGrams
        assertEquals(200.0, unit, 1e-9)
        assertEquals(82.5, Nutrition.percentForGrams(shown.portionGrams, unit), 1e-9)

        service.saveProduct(ProductInput(id = id, name = "Творог", kcal = 100.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = null))
        assertEquals(165.0, assertNotNull(service.getEntry(entry.id)).portionGrams, 1e-9)
        assertEquals(100.0, assertNotNull(service.getFoodSummary(FoodKind.Product, id)).shareGrams, 1e-9)
    }

    @Test
    fun `блюдо и граммы ингредиентов не зависят от массы упаковки`() = runTest {
        val cottage = service.saveProduct(
            ProductInput(name = "Творог", kcal = 100.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = 330.0),
        )
        val water = service.saveProduct(ProductInput(name = "Вода", kcal = 0.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val recipe = service.saveRecipe(
            RecipeInput(
                name = "Смесь",
                ingredients = listOf(RecipeIngredient(cottage, 80.0), RecipeIngredient(water, 20.0)),
                cookedWeightGrams = 100.0,
            ),
        )
        service.saveProduct(ProductInput(id = cottage, name = "Творог", kcal = 120.0, protein = 18.0, fat = 5.0, carbs = 3.0, packageGrams = 200.0))
        val stored = assertNotNull(service.getRecipe(recipe))
        assertEquals(listOf(80.0, 20.0), stored.ingredients.map { it.grams })
        assertEquals(100.0, stored.cookedWeightGrams, 1e-9)
        val summary = assertNotNull(service.getFoodSummary(FoodKind.Recipe, recipe))
        assertNull(summary.packageGrams)
        assertEquals(100.0, summary.shareGrams, 1e-9)
        assertEquals(96.0, assertNotNull(summary.per100).kcal, 1e-9)
    }

    @Test
    fun `второе такое же название продукта не сохраняется`() = runTest {
        val id = service.saveProduct(
            ProductInput(name = "Овсянка", kcal = 1.0, protein = 0.0, fat = 0.0, carbs = 0.0, tags = listOf("хлопья")),
        )
        assertEquals(
            DomainError.NameTaken,
            assertFailsWith<DomainException> {
                service.saveProduct(ProductInput(name = "Овсянка", kcal = 2.0, protein = 0.0, fat = 0.0, carbs = 0.0))
            }.error,
        )
        assertEquals(
            DomainError.NameTaken,
            assertFailsWith<DomainException> {
                service.saveProduct(ProductInput(name = " овсянка ", kcal = 3.0, protein = 0.0, fat = 0.0, carbs = 0.0))
            }.error,
        )
        service.archiveFood(FoodKind.Product, id)
        assertEquals(
            DomainError.NameTaken,
            assertFailsWith<DomainException> {
                service.saveProduct(ProductInput(name = "ОВСЯНКА", kcal = 4.0, protein = 0.0, fat = 0.0, carbs = 0.0))
            }.error,
        )
        val kept = assertNotNull(service.getProduct(id))
        assertEquals("Овсянка", kept.name)
        assertEquals(1.0, kept.kcal, 1e-9)
        assertEquals(listOf("хлопья"), kept.tags)
        assertEquals(1, store.products().size)
        val other = service.saveProduct(
            ProductInput(name = "Рис", kcal = 2.0, protein = 0.0, fat = 0.0, carbs = 0.0, tags = listOf("Овсянка")),
        )
        assertEquals(listOf("Овсянка"), assertNotNull(service.getProduct(other)).tags)
    }

    @Test
    fun `второе такое же название блюда не сохраняется`() = runTest {
        val product = service.saveProduct(ProductInput(name = "Рис", kcal = 1.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val id = service.saveRecipe(porridge(product, "Каша"))
        assertEquals(
            DomainError.NameTaken,
            assertFailsWith<DomainException> { service.saveRecipe(porridge(product, "каша")) }.error,
        )
        service.archiveFood(FoodKind.Recipe, id)
        assertEquals(
            DomainError.NameTaken,
            assertFailsWith<DomainException> { service.saveRecipe(porridge(product, " КАША ")) }.error,
        )
        val kept = assertNotNull(service.getRecipe(id))
        assertEquals("Каша", kept.name)
        assertEquals(1, store.recipes().size)
    }

    @Test
    fun `продукт и блюдо с одним названием сохраняются, своё имя не занято`() = runTest {
        val product = service.saveProduct(ProductInput(name = "Каша", kcal = 1.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val recipe = service.saveRecipe(porridge(product, "Каша"))
        service.saveProduct(ProductInput(id = product, name = "каша", kcal = 2.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        assertEquals("каша", assertNotNull(service.getProduct(product)).name)
        assertEquals(2.0, assertNotNull(service.getProduct(product)).kcal, 1e-9)
        service.saveRecipe(porridge(product, " Каша ", recipe))
        assertEquals("Каша", assertNotNull(service.getRecipe(recipe)).name)
    }

    @Test
    fun `тэги читаются обратно и не меняют карточку дня`() = runTest {
        val id = service.saveProduct(ProductInput(name = "Овсянка", kcal = 370.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val entry = service.addEntry("2026-12-02", FoodKind.Product, id, 125.0)
        val storedBefore = assertNotNull(store.entry(entry.id))
        service.saveProduct(
            ProductInput(
                id = id,
                name = "Овсянка",
                kcal = 370.0,
                protein = 13.0,
                fat = 7.0,
                carbs = 62.0,
                tags = listOf(" Хлопья ", "хлопья", "каша"),
            ),
        )
        val product = assertNotNull(service.getProduct(id))
        assertEquals(listOf("Хлопья", "каша"), product.tags)
        assertEquals(listOf("Хлопья", "каша"), assertNotNull(service.getFoodSummary(FoodKind.Product, id)).tags)
        val shown = assertNotNull(service.getEntry(entry.id))
        assertEquals("Овсянка", shown.nameSnapshot)
        assertEquals(storedBefore.per100, shown.per100)
        assertEquals(125.0, shown.portionGrams, 1e-9)
        val stored = assertNotNull(store.entry(entry.id))
        assertEquals("Овсянка", stored.nameSnapshot)
        assertEquals(storedBefore.per100, stored.per100)
        assertEquals(storedBefore.updatedAt, stored.updatedAt)
    }

    private fun porridge(productId: String, name: String, id: String? = null) = RecipeInput(
        id = id,
        name = name,
        ingredients = listOf(RecipeIngredient(productId, 10.0)),
        cookedWeightGrams = 10.0,
    )
    @Test
    fun `метки готового блюда и продукта сохраняются при правке словаря и переносе`() = runTest {
        val (oats, recipe) = oatmealPorridge(kcal = 401.0)
        val day = "2026-12-01"
        val foods = service.listFoodSummaries().associateBy { it.id }
        val grainLabels = setOf(FoodLabel.Carbs, FoodLabel.HighCalorie)
        val dishLabels = setOf(FoodLabel.Carbs)
        assertEquals(grainLabels, foods.getValue(oats).labels)
        assertEquals(dishLabels, foods.getValue(recipe).labels)
        val small = service.addEntry(day, FoodKind.Product, oats, 10.0)
        val large = service.addEntry(day, FoodKind.Product, oats, 200.0)
        val dish = service.addEntry(day, FoodKind.Recipe, recipe, 250.0)
        assertEquals(grainLabels, small.labels)
        assertEquals(grainLabels, large.labels)
        assertEquals(dishLabels, dish.labels)

        service.saveProduct(ProductInput(id = oats, name = "Овсянка", kcal = 100.0, protein = 20.0, fat = 0.0, carbs = 0.0))
        service.updateEntry(small.id, 500.0)
        val parsed = Backup.parse(Backup.toJson(service.exportBackup())) as BackupReadResult.Ok
        service.importBackup(parsed.data)
        val entries = service.loadDay(day).entries.associateBy { it.id }
        assertEquals(grainLabels, entries.getValue(small.id).labels)
        assertEquals(grainLabels, entries.getValue(large.id).labels)
        assertEquals(dishLabels, entries.getValue(dish.id).labels)
        assertEquals(500.0, Nutrition.entry(entries.getValue(small.id)).kcal)
        service.updateEntry(dish.id, 20.0, FoodRef(FoodKind.Product, oats))
        assertEquals(setOf(FoodLabel.Protein), assertNotNull(service.getEntry(dish.id)).labels)
    }
}

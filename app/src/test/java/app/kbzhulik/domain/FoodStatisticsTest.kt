package app.kbzhulik.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class FoodStatisticsTest {
    private val store = InMemoryDiaryStore()
    private val service = DiaryService(store)
    private val today = "2026-12-22"
    private val month = StatisticsSelection(StatisticsPeriod.Month, LocalDate.parse(today))
    private val product = Product("p", "Рис", 200.0, 10.0, 5.0, 25.0, false, 0, 0, null)

    private suspend fun load(kind: FoodKind = FoodKind.Product, period: StatisticsSelection = month) =
        service.loadFoodStatistics(kind, "p", period, today)

    @Test
    fun countsEachRecipeOnceAndCombinesRepeatedIngredients() = runTest {
        store.putProduct(product)
        val recipe = Recipe("p", "Рис", listOf(RecipeIngredient("p", 25.0), RecipeIngredient("p", 75.0)), 200.0, false, 0, 0, null)
        store.putRecipe(recipe)
        store.putRecipe(recipe.copy(id = "b", name = "Каша", cookedWeightGrams = 400.0))
        service.addEntry(today, FoodKind.Product, "p", 20.25)
        service.addEntry(today, FoodKind.Recipe, "p", 50.5)
        service.addEntry(today, FoodKind.Recipe, "b", 101.0)
        val modes = load()
        val direct = modes.direct
        assertEquals(1, direct.portions)
        assertEquals(20.25, direct.grams)
        val all = modes.includingRecipes
        assertEquals(3, all.portions)
        assertEquals(70.75, all.history.single().grams)
        assertEquals(70.75 / 3, all.average)
        assertEquals(Nutrition.portion(product.per100, 70.75), all.nutrients)
        val dish = load(FoodKind.Recipe).direct
        assertEquals(50.5, dish.grams)
        assertEquals(1, dish.portions)
        assertEquals(50.5, dish.nutrients.kcal)
    }

    @Test
    fun datesAndTotalsFollowWindowAndCurrentProduct() = runTest {
        store.putProduct(product)
        for (day in listOf("2026-11-30", "2026-12-01", today, "2026-12-23")) {
            service.addEntry(day, FoodKind.Product, "p", 12.5)
        }
        store.putProduct(product.copy(name = "Рис белый", kcal = 300.0))
        val data = load().direct
        assertEquals("Рис белый", data.name)
        assertEquals(22, data.dayCount)
        assertEquals(listOf(22, 1), data.history.map { it.date.dayOfMonth })
        assertEquals(25.0, data.grams)
        assertEquals(75.0, data.nutrients.kcal)
        assertEquals(data.grams, data.days.values.sumOf { it.grams })
        assertEquals(data.nutrients, Nutrition.sum(data.days.values.map { it.nutrients }))
        val date = LocalDate.parse(today)
        assertEquals(1, load(period = StatisticsSelection(StatisticsPeriod.Custom, date, date)).direct.portions)
    }

    @Test
    fun recipeOnlyProductUsesOneReadForBothModes() = runTest {
        store.putProduct(product)
        store.putRecipe(Recipe("r", "Каша", listOf(RecipeIngredient("p", 50.0)), 100.0, false, 0, 0, null))
        service.addEntry(today, FoodKind.Recipe, "r", 80.0)
        var reads = 0
        val countingStore = object : DiaryStore by store {
            override suspend fun entriesBetween(first: String, last: String): List<DiaryEntry> {
                reads++
                return store.entriesBetween(first, last)
            }
        }
        val modes = DiaryService(countingStore).loadFoodStatistics(FoodKind.Product, "p", month, today)
        assertEquals(emptyList(), modes.direct.history)
        assertEquals(40.0, modes.includingRecipes.grams)
        assertEquals(1, reads)
    }

    @Test
    fun excludesManualAndUnrelatedEntries() = runTest {
        store.putProduct(product)
        store.putProduct(product.copy(id = "other", name = "Другой"))
        service.addEntry(today, FoodKind.Product, "other", 100.0)
        store.putEntry(DiaryEntry("m", today, null, "", product.name, 50.0, Nutrients.Zero, 0, 0, manual = ManualMeal(kcal = 30.0)))
        val empty = load().includingRecipes
        assertEquals(emptyList(), empty.history)
        assertNull(empty.average)
        assertEquals(Nutrients.Zero, empty.nutrients)
    }
}

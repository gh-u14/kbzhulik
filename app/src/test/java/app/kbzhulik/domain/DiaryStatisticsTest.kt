package app.kbzhulik.domain

import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DiaryStatisticsTest {
    private val store = InMemoryDiaryStore()
    private val service = DiaryService(store)
    private val product = ProductInput(name = "Тест", kcal = 100.0, protein = 10.0, fat = 0.0, carbs = 5.0)
    private val calories = NutrientMetric.Calories
    private val DiaryStatistics.kcal get() = nutrients.getValue(calories)

    @Test
    fun pastPeriodAverageUsesTodaysCalorieGoal() = runTest {
        val id = service.saveProduct(product)
        service.addEntry("2026-01-01", FoodKind.Product, id, 100.0)
        service.addEntry("2026-01-02", FoodKind.Product, id, 200.0)
        suspend fun load() = service.loadStatistics("2026-01-01", StatisticsPeriod.Month, "2026-02-10")
        assertNull(load().calorieGoalFraction)
        service.setGoal(calories, GoalCondition(GoalMode.Minimum, lower = 100.0), "2026-01-01")
        assertEquals(1f, load().calorieGoalFraction)
        service.setGoal(calories, GoalCondition(GoalMode.Range, 120.0, 200.0), "2026-02-10")
        service.setGoal(calories, GoalCondition(GoalMode.Maximum, upper = 300.0), "2026-02-11")
        assertEquals(0.75f, load().calorieGoalFraction)
        service.setGoal(calories, GoalCondition(GoalMode.None), "2026-02-10")
        assertNull(load().calorieGoalFraction)
    }

    @Test
    fun calorieSplitUsesRecordedCaloriesAndEntryTypeAcrossPeriods() = runTest {
        val id = service.saveProduct(product.copy(kcal = 500.0))
        service.addEntry("2026-01-31", FoodKind.Product, id, 300.0)
        service.saveManual("2026-02-01", ManualMeal(500.0, 10.0, 0.0, 0.0), product.name, 250.0)
        val today = "2026-02-01"
        val january = service.loadStatistics("2026-01-31", StatisticsPeriod.Month, today)
        val february = service.loadStatistics(today, StatisticsPeriod.Month, today)
        val week = service.loadStatistics(today, StatisticsPeriod.Week, today)
        assertEquals(0.0, january.calorieSplit?.manualFraction)
        assertEquals(1.0, february.calorieSplit?.manualFraction)
        assertEquals(CalorieSplit(1500.0, 500.0), week.calorieSplit)
        assertEquals(0.25, week.calorieSplit?.manualFraction)
        assertEquals(0.75, week.calorieSplit?.dictionaryFraction)
    }

    @Test
    fun zeroCaloriesHaveNoSplitEvenWithMacros() = runTest {
        val date = "2026-01-01"
        service.saveManual(date, ManualMeal(0.0, 10.0, 0.0, 0.0))
        val stats = service.loadStatistics(date, StatisticsPeriod.Month, date)
        assertNull(stats.calorieSplit)
        assertEquals(MacroShares(1.0, 0.0, 0.0), stats.macroShares)
    }

    @Test
    fun onlyProteinAccountsForAllEnergy() = runTest {
        val id = service.saveProduct(product.copy(carbs = 0.0))
        service.addEntry("2026-01-01", FoodKind.Product, id, 50.0)
        val stats = service.loadStatistics("2026-01-01", StatisticsPeriod.Month, "2026-01-01")
        assertEquals(MacroShares(1.0, 0.0, 0.0), stats.macroShares)
    }

    @Test
    fun zeroMacrosKeepLabelCaloriesWithoutShares() = runTest {
        val id = service.saveProduct(product.copy(protein = 0.0, carbs = 0.0))
        service.addEntry("2026-01-01", FoodKind.Product, id, 100.0)
        val stats = service.loadStatistics("2026-01-01", StatisticsPeriod.Month, "2026-01-01")
        assertNull(stats.macroShares)
        assertEquals(CalorieSplit(100.0, 0.0), stats.calorieSplit)
        assertEquals(100.0, stats.kcal.average)
    }

    @Test
    fun sharesUsePeriodGramsIncludingCookedPortions() = runTest {
        val id = service.saveProduct(product)
        val dish = service.saveRecipe(
            RecipeInput(name = "Блюдо", ingredients = listOf(RecipeIngredient(id, 200.0)), cookedWeightGrams = 100.0),
        )
        val oil = service.saveProduct(product.copy(name = "Масло", kcal = 900.0, protein = 0.0, fat = 100.0, carbs = 0.0))
        service.addEntry("2026-01-01", FoodKind.Recipe, dish, 50.0)
        service.addEntry("2026-01-02", FoodKind.Product, oil, 20.0)
        service.addEntry("2026-01-03", FoodKind.Product, id, 100.0)
        val stats = service.loadStatistics("2026-01-01", StatisticsPeriod.Month, "2026-01-02")
        assertEquals(MacroShares(40.0 / 240, 180.0 / 240, 20.0 / 240), stats.macroShares)
        assertEquals(140.0, stats.kcal.average)
    }

    @Test
    fun weekSpansYearsAndDistinguishesZeroFromGaps() = runTest {
        val id = service.saveProduct(product)
        service.addEntry("2025-12-29", FoodKind.Product, id, 100.0)
        service.addEntry("2026-01-04", FoodKind.Product, id, 200.0)
        service.setWeight("2026-01-01", 70.0)
        val stats = service.loadStatistics("2026-01-01", StatisticsPeriod.Week, "2026-01-05")
        assertEquals(7, stats.points.size)
        assertEquals(100.0, stats.points.first().nutrients?.kcal)
        assertEquals(200.0, stats.points.last().nutrients?.kcal)
        assertNull(stats.points[3].nutrients)
        assertEquals(70.0, stats.points[3].weightKg)
        assertEquals(2, stats.foodDays)
        assertEquals(150.0, stats.kcal.average)
        assertEquals(100.0, stats.kcal.minimum)
        assertEquals(200.0, stats.kcal.maximum)
        assertEquals(0.0, stats.nutrients.getValue(NutrientMetric.Fat).average)
        assertNull(stats.kcal.change)
        assertNull(stats.kcal.goals.fraction)
        assertNull(stats.weight.change)
    }

    @Test
    fun leapYearUsesDailyValuesAndIndependentWeighings() = runTest {
        val id = service.saveProduct(product)
        service.addEntry("2024-01-01", FoodKind.Product, id, 100.0)
        service.addEntry("2024-02-01", FoodKind.Product, id, 200.0)
        service.addEntry("2024-02-29", FoodKind.Product, id, 300.0)
        service.setWeight("2024-02-29", 69.0)
        service.setWeight("2024-01-01", 72.0)
        service.setWeight("2024-01-02", 72.0)
        val stats = service.loadStatistics("2024-02-29", StatisticsPeriod.Year, "2025-01-01")
        assertEquals(12, stats.points.size)
        assertEquals(250.0, stats.points[1].nutrients?.kcal)
        assertEquals(2, stats.points[1].foodDays)
        assertEquals(200.0, stats.kcal.average)
        assertEquals(71.0, stats.weight.average)
        assertEquals(3, stats.weight.count)
        assertEquals(-3.0, stats.weight.change)
        assertEquals("2024-02-29", stats.weight.last?.date)
        assertNull(stats.points[2].weightKg)
    }

    @Test
    fun currentMonthCutsOffBothSidesAndSkipsFutureRecords() = runTest {
        val id = service.saveProduct(product)
        for ((date, grams) in listOf("2024-01-02" to 50.0, "2024-01-03" to 75.0,
            "2024-02-02" to 150.0, "2024-02-03" to 250.0)) {
            service.addEntry(date, FoodKind.Product, id, grams)
        }
        service.setWeight("2024-02-03", 70.0)
        val stats = service.loadStatistics("2024-02-01", StatisticsPeriod.Month, "2024-02-02")
        assertEquals(29, stats.points.size)
        assertEquals(LocalDate.parse("2024-01-02"), stats.previous?.endInclusive)
        assertEquals(100.0, stats.kcal.change)
        assertEquals(1, stats.foodDays)
        assertNull(stats.points[2].nutrients)
        assertNull(stats.weight.average)
        val full = service.loadStatistics("2024-02-01", StatisticsPeriod.Month, "2024-03-01")
        assertEquals(LocalDate.parse("2024-01-31"), full.previous?.endInclusive)
        assertEquals(62.5, full.kcal.previousAverage)
    }

    @Test
    fun weightOnlyAndShortPreviousMonth() = runTest {
        service.setWeight("2024-03-25", 67.5)
        val stats = service.loadStatistics("2024-03-01", StatisticsPeriod.Month, "2024-03-30")
        assertEquals(LocalDate.parse("2024-02-29"), stats.previous?.endInclusive)
        assertEquals(67.5, stats.weight.average)
        assertNull(stats.weight.change)
        assertTrue(stats.nutrients.values.all { it.average == null })
        val future = service.loadStatistics("2024-03-01", StatisticsPeriod.Month, "2024-02-01")
        assertNull(future.included)
        assertNull(future.previous)
        assertEquals(0, future.weight.count)
    }

    @Test
    fun historyIncludesEarlierConditionsAndSeparatesToday() = runTest {
        val id = service.saveProduct(product)
        for (day in 1..6) service.addEntry("2026-06-0$day", FoodKind.Product, id, 100.0)
        service.setGoal(calories, GoalCondition(GoalMode.Minimum, lower = 100.0), "2026-05-01")
        service.setGoal(calories, GoalCondition(GoalMode.None), "2026-06-03")
        service.setGoal(calories, GoalCondition(GoalMode.Maximum, upper = 99.99), "2026-06-04")
        service.setGoal(calories, GoalCondition(GoalMode.Range, 90.0, 100.0), "2026-06-05")
        val stats = service.loadStatistics("2026-06-01", StatisticsPeriod.Week, "2026-06-06")
        assertEquals(GoalResults(3, 4), stats.kcal.goals)
        assertEquals(0.75, stats.kcal.goals.fraction)
        assertEquals(GoalStatus.Met, stats.today?.status(calories, completed = false))
        assertNull(stats.nutrients.getValue(NutrientMetric.Protein).goals.fraction)
        for (day in stats.days) assertEquals(service.goalsOn(day.date.toString()), day.goals)
    }

    @Test
    fun reloadFollowsDiarySnapshotsDeletionAndImport() = runTest {
        val date = "2026-06-01"
        suspend fun load() = service.loadStatistics(date, StatisticsPeriod.Week, "2026-06-08")
        val id = service.saveProduct(product)
        val entry = service.addEntry(date, FoodKind.Product, id, 50.0)
        assertEquals(50.0, load().kcal.average)
        service.saveProduct(product.copy(id = id, kcal = 200.0))
        store.putEntry(entry) // Устаревший снимок при наличии позиции.
        assertEquals(100.0, load().kcal.average)
        assertEquals(Nutrition.summarize(service.loadDay(date).entries), load().points.first().nutrients)
        service.setGoal(calories, GoalCondition(GoalMode.Maximum, upper = 75.0), date)
        assertEquals(GoalResults(0, 1), load().kcal.goals)
        store.deleteProduct(id)
        assertEquals(50.0, load().kcal.average)
        assertEquals(GoalResults(1, 1), load().kcal.goals)
        val backup = service.exportBackup()
        service.deleteEntry(entry.id)
        assertNull(load().kcal.average)
        service.importBackup(backup)
        assertEquals(50.0, load().kcal.average)
        assertEquals(GoalResults(1, 1), load().kcal.goals)
    }

    @Test
    fun sourcesCountRecipeOnceAndCombineOnlySeparateProductPortions() = runTest {
        val id = service.saveProduct(product)
        val dish = service.saveRecipe(
            RecipeInput(name = "Блюдо", ingredients = listOf(RecipeIngredient(id, 200.0)), cookedWeightGrams = 100.0),
        )
        service.addEntry("2026-01-05", FoodKind.Product, id, 25.0)
        service.addEntry("2026-01-06", FoodKind.Product, id, 75.0)
        service.addEntry("2026-01-06", FoodKind.Recipe, dish, 150.0)
        val data = service.loadStatistics("2026-01-06", StatisticsPeriod.Week, "2026-01-06")
        assertEquals(listOf(
            NutrientSource(FoodRef(FoodKind.Recipe, dish), "Блюдо", 300.0, 0.75),
            NutrientSource(FoodRef(FoodKind.Product, id), "Тест", 100.0, 0.25),
        ), data.kcal.sources)
        assertEquals(listOf(30.0, 10.0), data.nutrients.getValue(NutrientMetric.Protein).sources.map { it.amount })
        assertEquals(listOf(15.0, 5.0), data.nutrients.getValue(NutrientMetric.Carbs).sources.map { it.amount })
        assertTrue(data.nutrients.getValue(NutrientMetric.Fat).sources.isEmpty())
    }

    @Test
    fun identicalNamesAndOverlappingIdsRemainDistinctAndIgnoreLabels() = runTest {
        val date = "2026-01-06"
        val refs = listOf(FoodRef(FoodKind.Product, "a"), FoodRef(FoodKind.Product, "b"), FoodRef(FoodKind.Recipe, "a"))
        refs.forEachIndexed { index, ref ->
            store.putEntry(DiaryEntry(
                index.toString(), date, ref.kind, ref.id, "Тест", (index + 1) * 10.0,
                Nutrients(100.0, 0.0, 0.0, 0.0), 0, 0, labelPer100 = Nutrients(500.0, 0.0, 0.0, 0.0),
            ))
        }
        val sources = service.loadStatistics(date, StatisticsPeriod.Week, date).kcal.sources
        assertEquals(refs.reversed(), sources.map { it.food })
        assertEquals(listOf(30.0, 20.0, 10.0), sources.map { it.amount })
        assertEquals(0.5, sources.first().fraction)
    }

    @Test
    fun sourcesFollowPeriodAndExcludeComparisonAndFuture() = runTest {
        val id = service.saveProduct(product)
        service.addEntry("2026-01-04", FoodKind.Product, id, 50.0)
        service.addEntry("2026-01-05", FoodKind.Product, id, 100.0)
        service.addEntry("2026-01-07", FoodKind.Product, id, 200.0)
        val today = "2026-01-06"
        val week = service.loadStatistics(today, StatisticsPeriod.Week, today)
        assertEquals(100.0, week.kcal.sources.single().amount)
        assertEquals(1.0, week.kcal.sources.single().fraction)
        assertEquals(150.0, service.loadStatistics(today, StatisticsPeriod.Month, today).kcal.sources.single().amount)
        val empty = service.loadStatistics("2025-12-01", StatisticsPeriod.Month, today)
        assertTrue(empty.nutrients.values.all { it.sources.isEmpty() })
    }

    @Test
    fun frequencyCountsDistinctDaysIncludingTodayAndKeepsRecipesWhole() = runTest {
        val id = service.saveProduct(product)
        val dish = service.saveRecipe(
            RecipeInput(name = "Блюдо", ingredients = listOf(RecipeIngredient(id, 200.0)), cookedWeightGrams = 100.0),
        )
        repeat(3) { service.addEntry("2026-01-01", FoodKind.Product, id, 10.0) }
        service.addEntry("2026-01-03", FoodKind.Recipe, dish, 150.0)
        service.addEntry("2026-01-08", FoodKind.Product, id, 10.0)
        service.addEntry("2026-01-09", FoodKind.Product, id, 10.0)
        service.addEntry("2025-12-31", FoodKind.Product, id, 10.0)
        val data = service.loadStatistics("2026-01-08", StatisticsPeriod.Month, "2026-01-08")
        assertEquals(3, data.foodDays)
        assertEquals(listOf(
            FoodFrequency(FoodRef(FoodKind.Product, id), "Тест", 2, 8),
            FoodFrequency(FoodRef(FoodKind.Recipe, dish), "Блюдо", 1, 8),
        ), data.frequentFoods)
        assertEquals(0.25, data.frequentFoods.first().fraction)
    }

    @Test
    fun productFrequencyUnitesDirectAndRecipeDaysWithoutSplittingSources() = runTest {
        val id = service.saveProduct(product)
        val other = service.saveProduct(product.copy(name = "Арахис"))
        val first = service.saveRecipe(RecipeInput(
            name = "Каша", ingredients = listOf(RecipeIngredient(id, 100.0)), cookedWeightGrams = 100.0,
        ))
        val second = service.saveRecipe(RecipeInput(
            name = "Смесь", ingredients = listOf(RecipeIngredient(id, 50.0), RecipeIngredient(other, 50.0)),
            cookedWeightGrams = 100.0,
        ))
        val day = "2026-01-01"
        service.addEntry(day, FoodKind.Product, id, 100.0)
        service.addEntry(day, FoodKind.Recipe, first, 100.0)
        service.addEntry(day, FoodKind.Recipe, second, 100.0)
        service.addEntry("2026-01-03", FoodKind.Recipe, first, 100.0)
        val today = "2026-01-04"
        val data = service.loadStatistics(today, StatisticsPeriod.Month, today)
        assertEquals(listOf(
            FoodFrequency(FoodRef(FoodKind.Product, id), "Тест", 2, 4),
            FoodFrequency(FoodRef(FoodKind.Product, other), "Арахис", 1, 4),
        ), data.frequentProducts)
        assertEquals(listOf(0.5, 0.25), data.frequentProducts.map { it.fraction })
        assertEquals(mapOf("Каша" to 2, "Смесь" to 1, "Тест" to 1), data.frequentFoods.associate { it.name to it.days })
        assertEquals(mapOf("Каша" to 0.5, "Смесь" to 0.25, "Тест" to 0.25), data.kcal.sources.associate { it.name to it.fraction })
    }

    @Test
    fun productFrequencySkipsManualMealsAndMissingRecipes() = runTest {
        val id = service.saveProduct(product)
        val dish = service.saveRecipe(
            RecipeInput(name = "Блюдо", ingredients = listOf(RecipeIngredient(id, 100.0)), cookedWeightGrams = 100.0),
        )
        val date = "2026-01-04"
        service.addEntry(date, FoodKind.Recipe, dish, 100.0)
        store.deleteRecipe(dish)
        service.saveManual(date, ManualMeal(100.0), "Тест")
        val data = service.loadStatistics(date, StatisticsPeriod.Month, date)
        assertTrue(data.frequentProducts.isEmpty())
        assertEquals("Блюдо", data.frequentFoods.single().name)
    }

    @Test
    fun frequencyIncludesZeroCaloriesAndUsesWholePastMonth() = runTest {
        val id = service.saveProduct(product.copy(kcal = 0.0, protein = 0.0, carbs = 0.0))
        service.addEntry("2024-02-29", FoodKind.Product, id, 100.0)
        val today = "2024-03-10"
        val data = service.loadStatistics("2024-02-01", StatisticsPeriod.Month, today)
        assertTrue(data.kcal.sources.isEmpty())
        assertEquals(1.0 / 29, data.frequentFoods.single().fraction)
        assertTrue(service.loadStatistics(today, StatisticsPeriod.Month, today).frequentFoods.isEmpty())
        assertTrue(service.loadStatistics("2024-04-01", StatisticsPeriod.Month, today).frequentFoods.isEmpty())
    }

    @Test
    fun rollingWeightUsesCalendarHistoryWithoutChangingPeriodOrComparison() = runTest {
        val date = LocalDate.of(2026, 1, 1)
        service.setWeight("2025-12-25", 120.0)
        service.setWeight("2025-12-26", 60.0)
        service.setWeight("2025-12-31", 72.0)
        service.setWeight("2026-01-01", 78.0)
        val custom = service.loadStatistics(StatisticsSelection(StatisticsPeriod.Custom, date, date), date.toString())
        assertEquals(70.0, custom.days.single().rollingWeightKg)
        assertEquals(78.0, custom.weight.average)
        assertEquals(72.0, custom.weight.previousAverage)
        val month = service.loadStatistics(date.toString(), StatisticsPeriod.Month, "2026-01-02")
        assertEquals(70.0, month.days.first().rollingWeightKg)
        assertNull(month.days[1].rollingWeightKg)
        assertEquals(1, month.weight.count)
        val week = service.loadStatistics(date.toString(), StatisticsPeriod.Last7, date.toString())
        assertEquals(70.0, week.days.last().rollingWeightKg)
        assertEquals(84.0, week.days[5].rollingWeightKg)
        service.setWeight("2025-12-26", null)
        val sparse = service.loadStatistics(StatisticsSelection(StatisticsPeriod.Custom, date, date), date.toString())
        assertNull(sparse.days.single().rollingWeightKg)
    }
}

package app.kbzhulik.domain

import app.kbzhulik.ui.common.forecastTotal
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DiaryFlowTest {
    @Test
    fun fullRecipeAcrossMidnightEditRestoreAndDelete() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val day = "2026-12-31"
        val metric = NutrientMetric.Calories
        val dates = service.calendarMarks(YearMonth.of(2026, 12))
        val product = service.saveProduct(ProductInput(null, "Крупа", 300.0, 10.0, 4.0, 56.0))
        val recipe = service.saveRecipe(RecipeInput(
            name = "Каша", ingredients = listOf(RecipeIngredient(product, 100.0)), cookedWeightGrams = 250.0,
        ))
        val food = assertNotNull(service.getFoodSummary(FoodKind.Recipe, recipe))
        val grams = Nutrition.gramsForShare(1.0, food.shareGrams)
        assertEquals(250.0, grams)
        suspend fun total() = Nutrition.summarize(service.loadDay(day).entries)
        suspend fun stats(today: String) = service.loadStatistics(day, StatisticsPeriod.Month, today)
            .nutrients.getValue(metric)
        val forecast = forecastTotal(total(), Nutrition.portion(assertNotNull(food.per100), grams))
        val entry = service.addEntry(day, FoodKind.Recipe, recipe, grams)
        assertEquals(forecast, total())
        assertEquals(300.0, total().kcal)
        service.setGoal(metric, GoalCondition(GoalMode.Maximum, upper = 200.0), day)
        assertEquals(GoalResults(0, 0), stats(day).goals)
        val tomorrow = "2027-01-01"
        assertEquals(GoalResults(0, 1), stats(tomorrow).goals)
        service.updateEntry(entry.id, 125.0)
        assertEquals(150.0, total().kcal)
        assertEquals(GoalResults(1, 1), stats(tomorrow).goals)
        val backup = service.exportBackup()
        service.deleteEntry(entry.id)
        assertEquals(emptySet(), dates.first().keys)
        assertEquals(null, stats(tomorrow).average)
        service.importBackup(backup)
        assertEquals(setOf(day), dates.first().keys)
        assertEquals(150.0, stats(tomorrow).average)
        assertEquals(GoalResults(1, 1), stats(tomorrow).goals)
    }
}

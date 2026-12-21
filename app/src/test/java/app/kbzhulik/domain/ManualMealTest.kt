package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ManualMealTest {
    private val date = "2026-12-21"
    private val service = DiaryService(InMemoryDiaryStore())

    @Test
    fun distributesGramsAndCalculatesMissingCalories() {
        val examples = listOf(
            ManualMeal(510.0) to Nutrients(510.0, 30.0, 30.0, 30.0),
            ManualMeal(430.0, 10.0) to Nutrients(430.0, 10.0, 30.0, 30.0),
            ManualMeal(400.0, 20.0, 20.0) to Nutrients(400.0, 20.0, 20.0, 35.0),
            ManualMeal(400.0, fat = 0.0) to Nutrients(400.0, 50.0, 0.0, 50.0),
            ManualMeal(null, 5.0, 10.0, 20.0) to Nutrients(190.0, 5.0, 10.0, 20.0),
            ManualMeal(protein = 5.0) to Nutrients(20.0, 5.0, 0.0, 0.0),
            ManualMeal(40.0, 10.0) to Nutrients(40.0, 10.0, 0.0, 0.0),
        )
        for ((meal, expected) in examples) {
            assertFalse(meal.mismatch)
            assertEquals(expected, meal.total)
        }
    }

    @Test
    fun warnsOnlyOnRealConflicts() {
        assertTrue(ManualMeal(100.0, 5.0, 10.0, 20.0).mismatch)
        assertTrue(ManualMeal(500.0, 10.0, 10.0, 10.0).mismatch)
        assertTrue(ManualMeal(510.0, 0.0, 0.0, 0.0).mismatch)
        val over = ManualMeal(10.0, 5.0)
        assertTrue(over.mismatch)
        assertEquals(Nutrients(10.0, 5.0, 0.0, 0.0), over.total)
        assertFalse(ManualMeal(2.6, 0.1, 0.2, 0.1).mismatch)
    }

    @Test
    fun clearingExplicitZeroRestoresFractionalEstimate() {
        val meal = ManualMeal(400.0, fat = 0.0).copy(fat = null)
        assertEquals(400.0 / 17, meal.total.fat)
        assertFalse(meal.mismatch)
        assertFalse(ManualMeal().validFor(100.0))
        assertTrue(ManualMeal(0.0).validFor(100.0))
    }

    @Test
    fun editRestoreAndDeleteWithoutDictionary() = runTest {
        val meal = ManualMeal(101.0, 0.0)
        val entry = service.saveManual(date, meal)
        assertEquals("Непредвиденная трапеза", entry.nameSnapshot)
        assertEquals(100.0, entry.portionGrams)
        service.updateEntry(entry.id, 350.0)
        val restored = DiaryService(InMemoryDiaryStore())
        val result = Backup.parse(Backup.toJson(service.exportBackup()))
        restored.importBackup(assertIs<BackupReadResult.Ok>(result).data)
        val saved = restored.loadDay(date).entries.single()
        assertEquals(meal, saved.manual)
        assertEquals(350.0, saved.portionGrams)
        assertEquals(meal.total, Nutrition.entry(saved))
        assertEquals(Nutrition.scale(meal.total, 100 / 350.0), saved.labelPer100)
        assertTrue(restored.listFoodSummaries().isEmpty())
        restored.saveManual(date, ManualMeal(510.0), "Обед", 200.0, saved.id)
        assertEquals("Обед", restored.loadDay(date).entries.single().nameSnapshot)
        restored.deleteEntry(saved.id)
        assertNull(restored.getEntry(saved.id))
    }

    @Test
    fun mixedDaysKeepActualEnergyAndOneManualSource() = runTest {
        val id = service.saveProduct(ProductInput(name = "Суп", kcal = 100.0, protein = 1.0, fat = 2.0, carbs = 3.0))
        service.addEntry(date, FoodKind.Product, id, 200.0)
        service.saveManual(date, ManualMeal(100.0, 5.0, 10.0, 20.0), "Суп", 350.0)
        service.saveManual("2026-12-20", ManualMeal(510.0), "Ужин")
        val stats = service.loadStatistics(date, StatisticsPeriod.Month, date)
        assertEquals(405.0, stats.nutrients.getValue(NutrientMetric.Calories).average)
        assertEquals(18.5, stats.nutrients.getValue(NutrientMetric.Protein).average)
        val sources = stats.nutrients.getValue(NutrientMetric.Calories).sources
        assertEquals(listOf("Непредвиденные трапезы", "Суп"), sources.map { it.name })
        assertEquals(listOf(610.0, 200.0), sources.map { it.amount })
        assertEquals("Суп", stats.frequentFoods.single().name)
        assertEquals(id, FoodSearch.recent(service.listFoodSummaries()).single().id)
    }
}

package app.kbzhulik.ui

import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.*
import app.kbzhulik.ui.food.EntryEditorViewModel
import app.kbzhulik.ui.food.PortionViewModel
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class CustomPortionTest {
    private val date = "2026-12-04"
    private val service = DiaryService(InMemoryDiaryStore())
    private lateinit var dish: String
    private lateinit var cheese: String
    private lateinit var recipe: RecipeInput

    private fun scenario(check: suspend TestScope.(PortionViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val food = ProductInput(name = "Хлеб", kcal = 100.0, protein = 4.0, fat = 2.0, carbs = 10.0)
            val bread = service.saveProduct(food)
            val tomato = service.saveProduct(food.copy(name = "Томат"))
            cheese = service.saveProduct(food.copy(name = "Сыр", kcal = 300.0))
            recipe = RecipeInput(name = "Тост", cookedWeightGrams = 250.0, ingredients = listOf(
                RecipeIngredient(bread, 150.0), RecipeIngredient(tomato, 80.0), RecipeIngredient(cheese, 20.0),
            ))
            dish = service.saveRecipe(recipe)
            val add = PortionViewModel(service, SavedStateHandle(mapOf("date" to date, "kind" to "recipe", "id" to dish)))
            advanceUntilIdle()
            add.onShare("100")
            check(add)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun changeAndUndoOnlyAffectOneEntry() = scenario { add ->
        val plain = service.addEntry(date, FoodKind.Recipe, dish, 250.0)
        add.onIngredient(2, "30")
        assertEquals("260", add.state.value.grams)
        assertEquals(320.0, add.state.value.preview!!.kcal, 1e-8)
        add.onIngredient(2, "20")
        assertNull(add.state.value.composition.custom)
        assertEquals("250", add.state.value.grams)
        add.onIngredient(2, "30,5")
        add.submit()
        advanceUntilIdle()
        assertNull(service.getEntry(plain.id)!!.custom)
        val entry = service.loadDay(date).entries.single { it.id != plain.id }
        val edit = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)))
        advanceUntilIdle()
        assertEquals(listOf(150.0, 80.0, 30.5), edit.state.value.ingredients.map { it.grams })
        edit.onIngredient(0, "100")
        assertEquals("210,5", edit.state.value.grams)
        assertEquals(260.5, service.getEntry(entry.id)!!.portionGrams)
        edit.resetComposition()
        assertEquals("250", edit.state.value.grams)
        edit.submit()
        advanceUntilIdle()
        assertNull(service.getEntry(entry.id)!!.custom)
    }

    @Test
    fun invalidMassBlocksSavingAndPlainScalingHasNoMarker() = scenario { add ->
        add.onIngredient(1, "")
        add.onIngredient(2, "0")
        add.submit()
        advanceUntilIdle()
        assertTrue(service.loadDay(date).entries.isEmpty())
        assertNull(add.state.value.preview)
        add.resetComposition()
        add.onShare("25")
        add.submit()
        advanceUntilIdle()
        assertNull(service.loadDay(date).entries.single().custom)
    }

    @Test
    fun firstEditKeepsOtherRowsEvenForImportedYield() = scenario { _ ->
        service.saveRecipe(recipe.copy(id = dish, cookedWeightGrams = 200.0))
        val entry = service.addEntry(date, FoodKind.Recipe, dish, 200.0)
        val edit = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)))
        advanceUntilIdle()
        edit.onIngredient(2, "30")
        assertEquals("260", edit.state.value.grams)
        assertEquals(listOf(150.0, 80.0, 30.0), edit.state.value.ingredients.map { it.grams })
        edit.onGrams("130")
        assertEquals(listOf(75.0, 40.0, 15.0), edit.state.value.ingredients.map { it.grams })
        edit.submit()
        advanceUntilIdle()
        assertEquals(160.0, Nutrition.entry(service.getEntry(entry.id)!!).kcal, 1e-8)
    }

    @Test
    fun backupRepeatAndStatisticsUseStoredRecipe() = scenario { add ->
        add.onIngredient(2, "30")
        add.submit()
        advanceUntilIdle()
        service.saveRecipe(recipe.copy(id = dish, ingredients = recipe.ingredients.take(1), cookedWeightGrams = 150.0))
        val file = Backup.toJson(service.exportBackup())
        service.importBackup(assertIs<BackupReadResult.Ok>(Backup.parse(file)).data)
        val entry = service.loadDay(date).entries.single()
        assertEquals(320.0, Nutrition.entry(entry).kcal, 1e-8)
        val period = StatisticsSelection(StatisticsPeriod.Month, LocalDate.parse(date))
        assertEquals(30.0, service.loadFoodStatistics(FoodKind.Product, cheese, period, date).includingRecipes.grams)
        assertEquals(320.0, service.loadFoodStatistics(FoodKind.Recipe, dish, period, date).direct.nutrients.kcal, 1e-8)
        service.repeatToday(date, mapOf(entry.id to 130.0))
        val copy = service.loadDay(service.localToday()).entries.single { it.id != entry.id }
        assertEquals(15.0, copy.custom!!.rows(copy.portionGrams).last().grams)
        assertEquals(160.0, Nutrition.entry(copy).kcal, 1e-8)
    }
}

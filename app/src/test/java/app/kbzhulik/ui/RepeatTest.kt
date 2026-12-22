package app.kbzhulik.ui

import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.ui.food.RepeatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RepeatTest {
    private val today = DateKeys.today()
    private val past = DateKeys.shift(today, -3)
    private val store = InMemoryDiaryStore()
    private val service = DiaryService(store)
    private val product = ProductInput(name = "Рис", kcal = 350.0, protein = 7.0, fat = 1.0, carbs = 78.0, packageGrams = 375.0)

    private fun withMain(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun selectedMassSurvivesSwitchesAndDoubleSubmit() = withMain {
        val id = service.saveProduct(product)
        val original = service.addEntry(past, FoodKind.Product, id, 23.123456789)
        service.addEntry(past, FoodKind.Product, id, 75.0)
        val vm = RepeatViewModel(service, original.id)
        advanceUntilIdle()
        repeat(51) { vm.toggle() }
        val row = assertNotNull(vm.state.value.portion)
        assertEquals(original.portionGrams, row.grams)
        assertEquals(Nutrition.entry(original), row.nutrients)
        assertTrue(store.entriesOn(today).isEmpty())
        vm.submit()
        vm.submit()
        advanceUntilIdle()
        vm.submit()
        advanceUntilIdle()
        assertEquals(original.portionGrams, store.entriesOn(today).single().portionGrams)
        assertEquals(original, store.entry(original.id))
    }

    @Test
    fun productUsesPackageAndInvalidInputNeverSaves() = withMain {
        val entry = service.addEntry(today, FoodKind.Product, service.saveProduct(product), 100.0)
        val vm = RepeatViewModel(service, entry.id)
        advanceUntilIdle()
        vm.edit("0")
        vm.submit()
        advanceUntilIdle()
        assertNull(vm.state.value.portion?.nutrients)
        assertEquals(entry, store.entriesOn(today).single())
        vm.edit("42,5")
        assertEquals(Nutrition.portion(entry.per100, 42.5), vm.state.value.portion?.nutrients)
        vm.toggle()
        vm.edit("50")
        assertEquals(187.5, vm.state.value.portion?.grams)
        vm.toggle()
        assertEquals("187,5", vm.state.value.portion?.text)
        vm.submit()
        advanceUntilIdle()
        assertEquals(187.5, store.entriesOn(today).single { it.id != entry.id }.portionGrams)
        assertEquals(entry, store.entry(entry.id))
    }

    @Test
    fun recipeUsesCookedMassAndClosingWithoutSubmitWritesNothing() = withMain {
        val rice = service.saveProduct(product)
        val recipe = service.saveRecipe(RecipeInput(name = "Каша", ingredients = listOf(RecipeIngredient(rice, 200.0)), cookedWeightGrams = 600.0))
        val entry = service.addEntry(past, FoodKind.Recipe, recipe, 150.0)
        val vm = RepeatViewModel(service, entry.id)
        advanceUntilIdle()
        vm.toggle()
        assertEquals("25", vm.state.value.portion?.text)
        vm.edit("33,33333333")
        val expected = Nutrition.gramsForPercent(33.33333333, 600.0)
        repeat(60) { vm.toggle() }
        assertEquals(expected, vm.state.value.portion?.grams)
        assertEquals(Nutrition.portion(entry.per100, expected), vm.state.value.portion?.nutrients)
        assertEquals(listOf(entry), store.allEntries())
    }

    @Test
    fun manualKeepsInputAndTotalsWhenMassChangesInPercentMode() = withMain {
        val meal = ManualMeal(kcal = 420.0, fat = 0.0)
        val entry = service.saveManual(past, meal, "Ужин", 200.0)
        val vm = RepeatViewModel(service, entry.id)
        advanceUntilIdle()
        vm.toggle()
        assertNull(vm.state.value.portion?.unitGrams)
        vm.edit("50")
        assertEquals(meal.total, vm.state.value.portion?.nutrients)
        vm.submit()
        advanceUntilIdle()
        val copy = store.entriesOn(today).single()
        assertEquals(50.0, copy.portionGrams)
        assertEquals(meal, copy.manual)
        assertEquals(meal.total, Nutrition.entry(copy))
        assertEquals(entry, store.entry(entry.id))
    }
}

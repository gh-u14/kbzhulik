package app.kbzhulik.ui.dictionary

import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FieldError
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.ProductInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FoodEditorTest {
    private fun editor(service: DiaryService, id: String? = null) =
        FoodEditorViewModel(service, SavedStateHandle(mapOf("kind" to "recipe", "id" to id)))

    @Test
    fun replacementAndArchiveKeepRecipeAmounts() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val base = ProductInput(name = "Сыр", kcal = 200.0, protein = 10.0, fat = 15.0, carbs = 5.0,
                tags = listOf("Сырный", "Гауда"))
            val cheese = service.saveProduct(base)
            service.saveProduct(base.copy(name = "Творог", kcal = 100.0, tags = emptyList()))
            val vm = editor(service)
            val products = vm.state.value.products
            val match = FoodSearch.filter(products, "  АУД ").single()
            assertEquals(cheese, match.id)
            assertEquals(listOf(match), FoodSearch.filter(products, "сыр"))
            assertTrue(FoodSearch.filter(products, "   ").isEmpty())
            vm.onName("Сырная тарелка")
            vm.onIngredientPick(0, FoodSearch.filter(products, "вор").single())
            vm.onIngredientGrams(0, "50,5")
            assertEquals(50.5, vm.state.value.recipePreview!!.total.kcal)
            vm.onIngredientQuery(0, "ауд")
            vm.onIngredientPick(0, match)
            assertEquals("50,5", vm.state.value.rows.single().grams)
            val preview = vm.state.value.recipePreview!!
            assertEquals(101.0, preview.total.kcal)
            assertEquals(200.0, preview.per100.kcal, 1e-8)
            vm.submit()
            val id = (vm.state.value.result as FoodEditorResult.Saved).id
            service.archiveFood(FoodKind.Product, cheese)
            val edit = editor(service, id)
            val reopened = edit.state.value.recipePreview!!
            assertEquals(preview.total, reopened.total)
            assertEquals(preview.per100, reopened.per100)
            assertTrue(edit.state.value.products.single { it.id == cheese }.archived)
            assertTrue(FoodSearch.filter(edit.state.value.products, "сыр").isEmpty())
            edit.onIngredientGrams(0, "25.5")
            edit.submit()
            assertEquals(51.0, editor(service, id).state.value.recipePreview!!.total.kcal)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun errorsFollowRowsAndOnlyEditedFieldClears() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val vm = editor(DiaryService(InMemoryDiaryStore()))
            vm.addRow()
            vm.addRow()
            vm.onIngredientGrams(0, "12")
            vm.onIngredientGrams(2, "0")
            val rows = vm.state.value.rows
            vm.submit()
            vm.removeRow(rows[1].key)
            assertEquals(listOf(rows.first(), rows.last()), vm.state.value.rows)
            assertEquals(FieldError.NotPositive, vm.state.value.errors[FormKeys.ingredientGrams(1)])
            vm.onIngredientGrams(1, "7")
            assertEquals(FieldError.PickProduct, vm.state.value.errors[FormKeys.ingredientProduct(1)])
            vm.removeRow(rows.last().key)
            assertEquals(setOf(FormKeys.NAME, FormKeys.ingredientProduct(0)), vm.state.value.errors.keys)
            vm.removeRow(rows.first().key)
            assertTrue(vm.state.value.rows.isEmpty())
            assertEquals(setOf(FormKeys.NAME), vm.state.value.errors.keys)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

package app.kbzhulik.ui.dictionary

import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FieldError
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSearch
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.RecipeInput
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

    private fun copyEditor(service: DiaryService, kind: FoodKind, id: String) =
        FoodEditorViewModel(service, SavedStateHandle(mapOf("kind" to kind.json, "copyFrom" to id)))

    @Test
    fun productCopyRequiresFreeNameAndStartsWithoutHistory() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val kind = FoodKind.Product
            val name = "Очень длинное название ".repeat(20).trim()
            val id = service.saveProduct(ProductInput(null, name, 150.0, 5.12345678, 4.0, 20.0, 250.5, listOf("Тег", "Ещё")))
            val entry = service.addEntry("2026-12-20", kind, id, 42.0)
            val original = service.getProduct(id)!!
            copyEditor(service, kind, id).onName("Несохранённая копия")
            assertEquals(1, service.listFoodSummaries().size)
            val vm = copyEditor(service, kind, id)
            assertEquals(null, vm.state.value.existingId)
            assertEquals(name, vm.state.value.name)
            assertEquals("150", vm.state.value.kcal)
            vm.submit()
            assertEquals(FieldError.NameTaken, vm.state.value.errors[FormKeys.NAME])
            assertEquals(1, service.listFoodSummaries().size)
            vm.onName("Вариант")
            vm.onKcal("175")
            vm.submit()
            val newId = (vm.state.value.result as FoodEditorResult.Saved).id
            val copy = service.getProduct(newId)!!
            assertTrue(id != newId)
            assertEquals(original.copy(id = newId, name = "Вариант", kcal = 175.0, lastUsedAt = null,
                createdAt = copy.createdAt, updatedAt = copy.updatedAt), copy)
            assertEquals(null, service.lastPortionGrams(kind, newId))
            assertEquals(original, service.getProduct(id))
            assertEquals(entry, service.entryForEdit(entry.id).first)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun recipeCopyPreservesOrderedReferencesIncludingArchivedProduct() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val kind = FoodKind.Recipe
            val base = ProductInput(null, "Молоко", 60.0, 3.0, 3.0, 5.0)
            val milk = service.saveProduct(base)
            val cheese = service.saveProduct(base.copy(name = "Сыр"))
            val parts = listOf(RecipeIngredient(cheese, 10.12345678), RecipeIngredient(milk, 100.0))
            val id = service.saveRecipe(RecipeInput(null, "Соус", parts, parts.sumOf { it.grams }, listOf("Обед")))
            service.archiveFood(FoodKind.Product, cheese)
            val entry = service.addEntry("2026-12-20", kind, id, 50.0)
            val original = service.getRecipe(id)!!
            val vm = copyEditor(service, kind, id)
            assertEquals("Соус", vm.state.value.name)
            assertEquals(listOf("Сыр", "Молоко"), vm.state.value.rows.map { it.query })
            assertEquals("100", vm.state.value.rows.last().grams)
            vm.onName("Второй соус")
            vm.onIngredientGrams(1, "80,5")
            assertEquals(3, service.listFoodSummaries().size)
            vm.submit()
            val newId = (vm.state.value.result as FoodEditorResult.Saved).id
            val copy = service.getRecipe(newId)!!
            assertTrue(id != newId)
            assertEquals(listOf(parts.first(), RecipeIngredient(milk, 80.5)), copy.ingredients)
            assertEquals(original.tags, copy.tags)
            assertEquals(null, copy.lastUsedAt)
            assertEquals(null, service.lastPortionGrams(kind, newId))
            assertTrue(service.getProduct(cheese)!!.archived)
            assertEquals(original, service.getRecipe(id))
            assertEquals(entry, service.entryForEdit(entry.id).first)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

package app.kbzhulik.ui

import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryStore
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.ui.common.forecastTotal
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
    fun repeatForecastUsesTodayAndTracksChanges() = withMain {
        val id = service.saveProduct(product)
        val current = service.addEntry(today, FoodKind.Product, id, 100.0)
        val first = service.addEntry(past, FoodKind.Product, id, 50.0)
        val second = service.addEntry(past, FoodKind.Product, id, 25.0)
        val vm = RepeatViewModel(service, listOf(first.id, second.id))
        val sameDay = RepeatViewModel(service, listOf(current.id))
        val hidden = RepeatViewModel(service, listOf(current.id), showDayTotals = false)
        advanceUntilIdle()
        fun forecast() = vm.state.value.run { forecastTotal(dayBase, total) }
        assertEquals(Nutrition.portion(current.per100, 175.0), forecast())
        vm.edit(first.id, "75")
        assertEquals(Nutrition.portion(current.per100, 200.0), forecast())
        vm.remove(second.id)
        assertEquals(Nutrition.portion(current.per100, 175.0), forecast())
        assertEquals(Nutrition.entry(current), sameDay.state.value.dayBase)
        assertNull(hidden.state.value.dayBase)
        assertEquals(Nutrition.entry(current), hidden.state.value.total)
        assertEquals(listOf(current), store.entriesOn(today))
    }

    @Test
    fun selectedMassSurvivesSwitchesAndDoubleSubmit() = withMain {
        val id = service.saveProduct(product)
        val original = service.addEntry(past, FoodKind.Product, id, 23.123456789)
        service.addEntry(past, FoodKind.Product, id, 75.0)
        val vm = RepeatViewModel(service, listOf(original.id))
        advanceUntilIdle()
        repeat(51) { vm.toggle() }
        val row = vm.state.value.rows.single()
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
        val vm = RepeatViewModel(service, listOf(entry.id))
        advanceUntilIdle()
        vm.edit(entry.id, "0")
        vm.submit()
        advanceUntilIdle()
        assertNull(vm.state.value.rows.single().nutrients)
        assertEquals(entry, store.entriesOn(today).single())
        vm.edit(entry.id, "42,5")
        assertEquals(Nutrition.portion(entry.per100, 42.5), vm.state.value.rows.single().nutrients)
        vm.toggle()
        vm.edit(entry.id, "50")
        assertEquals(187.5, vm.state.value.rows.single().grams)
        vm.toggle()
        assertEquals("187,5", vm.state.value.rows.single().text)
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
        val vm = RepeatViewModel(service, listOf(entry.id))
        advanceUntilIdle()
        vm.toggle()
        assertEquals("25", vm.state.value.rows.single().text)
        vm.edit(entry.id, "33,33333333")
        val expected = Nutrition.gramsForPercent(33.33333333, 600.0)
        repeat(60) { vm.toggle() }
        assertEquals(expected, vm.state.value.rows.single().grams)
        assertEquals(Nutrition.portion(entry.per100, expected), vm.state.value.rows.single().nutrients)
        assertEquals(listOf(entry), store.allEntries())
    }

    @Test
    fun manualKeepsInputAndTotalsWhenMassChangesInPercentMode() = withMain {
        val meal = ManualMeal(kcal = 420.0, fat = 0.0)
        val entry = service.saveManual(past, meal, "Ужин", 200.0)
        val vm = RepeatViewModel(service, listOf(entry.id))
        advanceUntilIdle()
        vm.toggle()
        assertNull(vm.state.value.rows.single().unitGrams)
        vm.edit(entry.id, "50")
        assertEquals(meal.total, vm.state.value.rows.single().nutrients)
        vm.submit()
        advanceUntilIdle()
        val copy = store.entriesOn(today).single()
        assertEquals(50.0, copy.portionGrams)
        assertEquals(meal, copy.manual)
        assertEquals(meal.total, Nutrition.entry(copy))
        assertEquals(entry, store.entry(entry.id))
    }

    @Test
    fun mixedUnitsRemainIndependentWhenRemovingRows() = withMain {
        val rice = service.saveProduct(product)
        val recipe = service.saveRecipe(RecipeInput(name = "Каша", ingredients = listOf(RecipeIngredient(rice, 200.0)), cookedWeightGrams = 600.0))
        val pack = service.addEntry(past, FoodKind.Product, rice, 75.0)
        val dish = service.addEntry(past, FoodKind.Recipe, recipe, 150.0)
        val manual = service.saveManual(past, ManualMeal(kcal = 200.0), grams = 90.0)
        val vm = RepeatViewModel(service, listOf(pack.id, dish.id, manual.id))
        advanceUntilIdle()
        vm.edit(pack.id, "187,5")
        vm.toggle()
        assertEquals(listOf("50", "25", "90"), vm.state.value.rows.map { it.text })
        vm.edit(dish.id, "50")
        vm.edit(manual.id, "55")
        assertEquals(listOf(187.5, 300.0, 55.0), vm.state.value.rows.map { it.grams })
        val expected = Nutrition.sum(listOf(
            Nutrition.portion(pack.per100, 187.5), Nutrition.portion(dish.per100, 300.0), Nutrition.entry(manual),
        ))
        assertEquals(expected, vm.state.value.total)
        repeat(30) { vm.toggle() }
        vm.remove(manual.id)
        vm.remove(pack.id)
        assertTrue(vm.state.value.percent)
        assertEquals("50", vm.state.value.rows.single().text)
        assertEquals(Nutrition.portion(dish.per100, 300.0), vm.state.value.total)
        vm.submit()
        advanceUntilIdle()
        assertEquals(300.0, store.entriesOn(today).single().portionGrams)
    }

    @Test
    fun sameProductRepeatsInDiaryOrderEvenWithFrozenClock() = withMain {
        val frozen = DiaryService(store, now = { 1800000000000L })
        val id = frozen.saveProduct(product)
        val originals = listOf(20.0, 40.0, 60.0).map { frozen.addEntry(past, FoodKind.Product, id, it) }
        val ordered = store.entriesOn(past)
        val vm = RepeatViewModel(frozen, ordered.reversed().map { it.id })
        advanceUntilIdle()
        vm.edit(ordered[1].id, "12,5")
        vm.submit()
        vm.submit()
        advanceUntilIdle()
        val copies = store.allEntries().filter { it.date != past }.sortedBy { it.createdAt }
        assertEquals(listOf(ordered.first().portionGrams, 12.5, ordered.last().portionGrams), copies.map { it.portionGrams })
        assertEquals(3, copies.map { it.createdAt }.distinct().size)
        assertEquals(originals.toSet(), store.entriesOn(past).toSet())
    }

    @Test
    fun failureOnSecondWriteRollsBackEntriesAndRecentFood() = withMain {
        val rice = service.saveProduct(product)
        val items = listOf(20.0, 30.0).map { service.addEntry(past, FoodKind.Product, rice, it) }
        val before = store.product(rice)
        var writes = 0
        val failing = object : DiaryStore by store {
            override suspend fun putEntry(entry: DiaryEntry) {
                if (++writes == 2) error("Сбой записи")
                store.putEntry(entry)
            }
        }
        val vm = RepeatViewModel(DiaryService(failing), items.map { it.id })
        advanceUntilIdle()
        vm.submit()
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)
        assertEquals(2, writes)
        assertEquals(before, store.product(rice))
        assertTrue(store.entriesOn(today).isEmpty())
        assertEquals(items.toSet(), store.entriesOn(past).toSet())
        vm.submit()
        advanceUntilIdle()
        assertEquals(2, store.entriesOn(today).size)
    }

    @Test
    fun invalidMassOrMissingSourcePreventsWholeBatch() = withMain {
        val items = (1..35).map { service.saveManual(past, ManualMeal(kcal = it.toDouble())) }
        val vm = RepeatViewModel(service, items.map { it.id })
        advanceUntilIdle()
        vm.edit(items.last().id, "")
        vm.submit()
        advanceUntilIdle()
        assertTrue(store.entriesOn(today).isEmpty())
        vm.edit(items.last().id, "42")
        service.deleteEntry(items.first().id)
        vm.submit()
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)
        assertTrue(store.entriesOn(today).isEmpty())
    }
}

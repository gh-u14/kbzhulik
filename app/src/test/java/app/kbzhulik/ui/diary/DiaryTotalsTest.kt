package app.kbzhulik.ui.diary

import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryTotalsTest {
    @Test
    fun reverseFromVisibleFrameAndRemoveLastEntry() {
        val goal = Nutrients(1200.0, 80.0, 40.0, 130.0)
        val visible = interpolateTotals(Nutrients.Zero, goal, 0.5f)
        assertEquals(Nutrients(600.0, 40.0, 20.0, 65.0), visible)
        assertEquals(visible, interpolateTotals(visible, Nutrients.Zero, 0f))
        assertEquals(Nutrients(300.0, 20.0, 10.0, 32.5), interpolateTotals(visible, Nutrients.Zero, 0.5f))
        assertEquals(Nutrients.Zero, interpolateTotals(visible, Nutrients.Zero, 1f))
    }

    @Test
    fun finalFramePreservesDoublePrecisionAtRoundingBoundaries() {
        val large = Nutrients(9999999.99, 99999.9, 99999.9, 99999.9)
        val goal = Nutrients(999.5, 0.15, 1.05, 9.95)
        val end = interpolateTotals(large, goal, 1f)
        assertEquals(goal, end)
        assertEquals("1000", Format.kcal(end.kcal))
        assertEquals("0,2", Format.macro(end.protein))
    }

    @Test
    fun onlySavedChangesAnimateOnCurrentPage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val date = "2026-12-06"
            val next = "2026-12-07"
            val service = DiaryService(InMemoryDiaryStore())
            val vm = DiaryViewModel(service, SavedStateHandle()) { date }
            fun page(day: String = date) = vm.state.value.pages.getValue(day)
            advanceUntilIdle()
            assertFalse(page().animateTotals)
            val id = service.saveProduct(ProductInput(name = "Молоко", kcal = 50.0, protein = 3.0, fat = 2.0, carbs = 5.0))
            val entry = service.addEntry(date, FoodKind.Product, id, 100.0)
            vm.refresh(entryChanged = true)
            advanceUntilIdle()
            assertTrue(page().animateTotals)
            assertFalse(page(next).animateTotals)
            service.updateEntry(entry.id, 50.0)
            vm.refresh(entryChanged = true)
            advanceUntilIdle()
            assertTrue(page().animateTotals)
            assertEquals(Nutrients(25.0, 1.5, 1.0, 2.5), Nutrition.summarize(page().entries))
            vm.refresh()
            advanceUntilIdle()
            assertFalse(page().animateTotals)
            vm.requestDelete(entry)
            vm.confirmDelete()
            advanceUntilIdle()
            assertTrue(page().animateTotals)
            assertEquals(Nutrients.Zero, Nutrition.summarize(page().entries))
            vm.setDate(next)
            advanceUntilIdle()
            assertFalse(page(next).animateTotals)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

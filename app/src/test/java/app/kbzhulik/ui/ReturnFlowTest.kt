package app.kbzhulik.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.ui.diary.DaySlider
import app.kbzhulik.ui.dictionary.FoodEditorViewModel
import app.kbzhulik.ui.food.EntryEditorViewModel
import app.kbzhulik.ui.food.PortionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReturnFlowTest {
    private val date = "2026-12-04"

    private class Clock : MonotonicFrameClock {
        var frames = 0
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(frames++ * 1_000_000L)
    }

    @Test
    fun sectionsUseLongerReleaseButKeepButtonTiming() {
        val clock = Clock()
        runBlocking(clock) {
            val slider = SectionSlider(this, DictionarySection)
            slider.begin()
            slider.drag(0.5f)
            slider.settle(false)
            yield()
            assertEquals(DictionarySection, slider.current)
            assertEquals(240, clock.frames - 1)
            clock.frames = 0
            slider.select(SettingsSection)
            yield()
            assertEquals(320, clock.frames - 1)
        }
    }

    @Test
    fun daysUseLongerReleaseButKeepArrowTiming() {
        val clock = Clock()
        runBlocking(clock) {
            val slider = DaySlider(date, this, {}, {})
            slider.drag(-0.6f)
            slider.release(0f, 0f)
            yield()
            assertEquals(162, clock.frames - 1)
            clock.frames = 0
            DaySlider(date, this, {}, {}).go("2026-12-05")
            yield()
            assertEquals(270, clock.frames - 1)
        }
    }

    @Test
    fun savedPopOnlyAffectsTheOutgoingForm() {
        val form = SavedStateHandle()
        assertEquals(320, OpenMillis)
        assertEquals(320, form.popMillis())
        form.markSavedPop()
        assertEquals(405, form.popMillis())
        assertEquals(405, PredictiveBackMillis)
        assertEquals(320, SavedStateHandle().popMillis())
    }

    @Test
    fun invalidPortionCanBeCorrectedAndSavedOnlyOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            val service = DiaryService(store)
            val id = service.saveProduct(ProductInput(name = "Яблоко", kcal = 45.0, protein = 0.5, fat = 0.3, carbs = 10.0))
            val vm = PortionViewModel(service, SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id)))
            advanceUntilIdle()
            vm.onGrams("0")
            vm.submit()
            advanceUntilIdle()
            assertFalse(vm.state.value.done)
            assertNotNull(vm.state.value.gramsError)
            vm.onGrams("75")
            vm.submit()
            vm.submit()
            advanceUntilIdle()
            assertTrue(vm.state.value.done)
            vm.submit()
            advanceUntilIdle()
            assertEquals(75.0, store.entriesOn(date).single().portionGrams)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun replacementIsConsumedOnceAndKeepsGrams() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            val service = DiaryService(store)
            val food = ProductInput(name = "Яблоко", kcal = 45.0, protein = 0.5, fat = 0.3, carbs = 10.0)
            val first = service.saveProduct(food)
            val second = service.saveProduct(food.copy(name = "Груша"))
            val entry = service.addEntry(date, FoodKind.Product, first, 100.0)
            val saved = SavedStateHandle(mapOf("entryId" to entry.id))
            val vm = EntryEditorViewModel(service, saved)
            advanceUntilIdle()
            vm.onGrams("130")
            saved[EntryEditorViewModel.KEY_PICKED] = "product:$second"
            advanceUntilIdle()
            assertNull(saved.get<String>(EntryEditorViewModel.KEY_PICKED))
            vm.submit()
            advanceUntilIdle()
            vm.onGrams("150")
            vm.submit()
            advanceUntilIdle()
            val result = store.entriesOn(date).single()
            assertEquals(second, result.foodId)
            assertEquals(130.0, result.portionGrams)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun editorIgnoresSecondSaveDuringExit() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            val vm = FoodEditorViewModel(DiaryService(store), SavedStateHandle(mapOf("kind" to "product")))
            advanceUntilIdle()
            vm.onName("Молоко")
            vm.onKcal("50")
            vm.onProtein("3")
            vm.onFat("2")
            vm.onCarbs("5")
            vm.submit()
            advanceUntilIdle()
            assertNotNull(vm.state.value.result)
            vm.onName("Другая позиция")
            vm.submit()
            advanceUntilIdle()
            assertEquals("Молоко", store.products().single().name)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

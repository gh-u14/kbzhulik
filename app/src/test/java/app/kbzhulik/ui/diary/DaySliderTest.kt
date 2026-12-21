package app.kbzhulik.ui.diary

import androidx.compose.runtime.MonotonicFrameClock
import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DiaryStore
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.WeightRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class DaySliderTest {
    private val today = "2026-12-31"
    private val next = "2027-01-01"
    private val previous = "2026-12-30"

    private class Clock : MonotonicFrameClock {
        private var now = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(now.also { now += 16_000_000L })
    }

    @Test
    fun windowAcrossYearAndLeapDay() {
        assertEquals(listOf(today, previous, next), dayWindow(today))
        assertEquals("2024-02-29", dayWindow("2024-03-01")[1])
        assertEquals(listOf("9999-12-31", "9999-12-30"), dayWindow("9999-12-31"))
    }

    @Test
    fun previewAndCancelKeepDateAndJoinPages() = runBlocking(Clock()) {
        var selected = today
        val slider = DaySlider(today, this, {}, { selected = it })
        slider.drag(-0.7f)
        assertEquals(next, slider.target)
        assertEquals(today, selected)
        assertEquals(1081, slider.offset(next, 1081) - slider.offset(today, 1081))
        slider.release(0f, 0f, cancel = true)
        yield()
        assertEquals(today, selected)
        assertEquals(0, slider.offset(today, 1081))
    }

    @Test
    fun flingBackAndSlowSwipeForward() = runBlocking(Clock()) {
        val selected = mutableListOf<String>()
        val slider = DaySlider(today, this, {}, { selected.add(it) })
        slider.drag(0.12f)
        slider.release(600f, 2f)
        yield()
        val other = DaySlider(today, this, {}, { selected.add(it) })
        other.drag(-0.6f)
        other.release(0f, 0f)
        yield()
        assertEquals(listOf(previous, next), selected)
    }

    @Test
    fun calendarPreparesOnlyDestinationAndMovesOnce() = runBlocking(Clock()) {
        val date = "2022-01-01"
        val events = mutableListOf<String>()
        val slider = DaySlider(today, this, { events.add("load $it") }, { events.add("select $it") })
        slider.go(date)
        slider.go(next)
        assertEquals(-900, slider.offset(date, 900))
        yield()
        assertEquals(listOf("load $date", "select $date"), events)
        assertEquals(0, slider.offset(date, 900))
    }

    @Test
    fun windowRefreshesAfterEditingFoodAndDeletingEntry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val food = ProductInput(name = "Молоко", kcal = 50.0, protein = 3.0, fat = 2.0, carbs = 5.0)
            val id = service.saveProduct(food)
            val entry = service.addEntry(next, FoodKind.Product, id, 100.0)
            val saved = SavedStateHandle()
            val vm = DiaryViewModel(service, saved) { today }
            advanceUntilIdle()
            assertEquals(dayWindow(today).toSet(), vm.state.value.pages.keys)
            service.saveProduct(food.copy(id = id, name = "Молоко 2%"))
            vm.refresh()
            advanceUntilIdle()
            assertEquals(false, vm.setDate(today))
            assertEquals(false, vm.setDate("invalid"))
            assertEquals(true, vm.setDate(next))
            assertEquals(false, vm.setDate(next))
            assertEquals("Молоко 2%", vm.state.value.pages.getValue(next).entries.single().nameSnapshot)
            assertEquals(next, saved.get<String>("date"))
            vm.requestDelete(entry)
            vm.confirmDelete()
            advanceUntilIdle()
            assertEquals(0, vm.state.value.pages.getValue(next).entries.size)
            assertEquals(dayWindow(next).toSet(), vm.state.value.pages.keys)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun goalLinesFollowPageDateAndRefreshAfterEdits() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val metric = NutrientMetric.Calories
            val limit = GoalCondition(GoalMode.Maximum, upper = 100.0)
            service.setGoal(metric, limit, today)
            service.setGoal(metric, GoalCondition(GoalMode.None), next)
            val id = service.saveProduct(ProductInput(name = "Молоко", kcal = 50.0, protein = 3.0, fat = 2.0, carbs = 5.0))
            val entry = service.addEntry(today, FoodKind.Product, id, 100.0)
            val vm = DiaryViewModel(service, SavedStateHandle()) { today }
            fun page(date: String) = vm.state.value.pages.getValue(date)
            fun fill(): Float? {
                val day = page(today)
                return day.goals[metric]?.fraction(Nutrition.summarize(day.entries).kcal)
            }
            advanceUntilIdle()
            assertNull(page(previous).goals[metric])
            assertNull(page(next).goals[metric]?.fraction(50.0))
            assertNull(page(today).goals[NutrientMetric.Protein])
            assertEquals(0.5f, fill())
            service.updateEntry(entry.id, 300.0)
            vm.refresh(entryChanged = true)
            advanceUntilIdle()
            assertEquals(true, page(today).animateTotals)
            assertEquals(1f, fill())
            service.setGoal(metric, limit.copy(upper = 200.0), today)
            vm.refresh()
            advanceUntilIdle()
            assertEquals(0.75f, fill())
            vm.requestDelete(entry)
            vm.confirmDelete()
            advanceUntilIdle()
            assertEquals(0f, fill())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun delayedWeightWriteStaysWithItsDate() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = InMemoryDiaryStore()
            val gate = CompletableDeferred<Unit>()
            val store = object : DiaryStore by memory {
                override suspend fun putWeight(weight: WeightRecord) {
                    gate.await()
                    memory.putWeight(weight)
                }
            }
            val vm = DiaryViewModel(DiaryService(store), SavedStateHandle()) { today }
            runCurrent()
            vm.pickWeight(75.1)
            runCurrent()
            vm.setDate(next)
            assertNull(vm.state.value.pages.getValue(next).storedWeightKg)
            vm.pickWeight(75.2)
            vm.setDate(today)
            vm.pickWeight(75.3)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(75.3, memory.weight(today)?.kg)
            assertEquals(75.2, memory.weight(next)?.kg)
            assertEquals(75.3, vm.state.value.pages.getValue(today).storedWeightKg)
            assertEquals(75.2, vm.state.value.pages.getValue(next).storedWeightKg)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun lateCalendarResultDoesNotReplaceNewWindow() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val distant = "2020-01-01"
            val gate = CompletableDeferred<Unit>()
            val store = object : DiaryStore by InMemoryDiaryStore() {
                override suspend fun weight(date: String): WeightRecord? {
                    if (date == distant) gate.await()
                    return WeightRecord(date, 80.0, 1L)
                }
            }
            val vm = DiaryViewModel(DiaryService(store), SavedStateHandle()) { today }
            runCurrent()
            launch { vm.prepare(distant) }
            runCurrent()
            vm.setDate(next)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(next, vm.state.value.date)
            assertEquals(dayWindow(next).toSet(), vm.state.value.pages.keys)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun firstStartReadsEachEmptyDayOnceWithoutDictionary() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = InMemoryDiaryStore()
            val reads = mutableListOf<String>()
            val store = object : DiaryStore by memory {
                override suspend fun products() = memory.products().also { reads += "products" }
                override suspend fun recipes() = memory.recipes().also { reads += "recipes" }
                override suspend fun entriesOn(date: String) = memory.entriesOn(date).also { reads += date }
            }
            val vm = DiaryViewModel(DiaryService(store), SavedStateHandle()) { today }
            advanceUntilIdle()
            vm.onStart(entryChanged = false)
            advanceUntilIdle()
            assertEquals(dayWindow(today), reads)
            reads.clear()
            vm.onStart(entryChanged = false)
            advanceUntilIdle()
            assertEquals(dayWindow(today), reads)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun slowInitialLoadIsNotRestartedAndDoesNotAnimateFromZero() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = InMemoryDiaryStore()
            val gate = CompletableDeferred<Unit>()
            var count = 0
            val store = object : DiaryStore by memory {
                override suspend fun entriesOn(date: String) = memory.entriesOn(date).also {
                    if (date == today) {
                        count++
                        gate.await()
                    }
                }
            }
            val service = DiaryService(store)
            service.saveManual(today, app.kbzhulik.domain.ManualMeal(510.0))
            val vm = DiaryViewModel(service, SavedStateHandle()) { today }
            runCurrent()
            vm.onStart(entryChanged = false)
            runCurrent()
            assertEquals(1, count)
            assertNull(vm.state.value.pages[today])
            gate.complete(Unit)
            advanceUntilIdle()
            val page = vm.state.value.pages.getValue(today)
            assertEquals(510.0, Nutrition.summarize(page.entries).kcal)
            assertEquals(false, page.animateTotals)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredDayWaitsForItsScreenAndAllowsRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = InMemoryDiaryStore()
            var fail = true
            val store = object : DiaryStore by memory {
                override suspend fun entriesOn(date: String) = memory.entriesOn(date).also {
                    if (fail && date == previous) error("read error")
                }
            }
            val saved = SavedStateHandle(mapOf("date" to previous))
            val vm = DiaryViewModel(DiaryService(store), saved, startImmediately = false) { today }
            advanceUntilIdle()
            assertEquals(previous, vm.state.value.date)
            assertEquals(emptyMap(), vm.state.value.pages)
            vm.onStart(entryChanged = false)
            advanceUntilIdle()
            assertEquals(true, vm.state.value.pages.getValue(previous).loadFailed)
            fail = false
            vm.retry()
            advanceUntilIdle()
            assertEquals(DayPage(), vm.state.value.pages.getValue(previous))
        } finally {
            Dispatchers.resetMain()
        }
    }
}

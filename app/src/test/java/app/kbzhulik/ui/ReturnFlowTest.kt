package app.kbzhulik.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.lifecycle.SavedStateHandle
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DiaryStore
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.InMemoryDiaryStore
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.ui.common.forecastTotal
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
            assertEquals(225, clock.frames - 1)
            clock.frames = 0
            slider.select(SettingsSection)
            yield()
            assertEquals(StandardMotionMillis, clock.frames - 1)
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
            assertEquals(180, clock.frames - 1)
            clock.frames = 0
            DaySlider(date, this, {}, {}).go("2026-12-05")
            yield()
            assertEquals(StandardMotionMillis, clock.frames - 1)
        }
    }

    @Test
    fun motionScaleAndExceptions() {
        assertEquals(200, ShortMotionMillis)
        assertEquals(300, StandardMotionMillis)
        assertEquals(500, LongMotionMillis)
        assertEquals(100, IconPressMillis)
        assertEquals(800, LaunchFadeMillis)
        assertEquals(180, DiaryLoadingDelayMillis)
    }

    @Test
    fun savedPopOnlyAffectsTheOutgoingForm() {
        val form = SavedStateHandle()
        assertEquals(StandardMotionMillis, form.popMillis())
        form.markSavedPop()
        assertEquals(LongMotionMillis, form.popMillis())
        assertEquals(StandardMotionMillis, SavedStateHandle().popMillis())
    }

    @Test
    fun swipeTimingHandlesDirectionSpeedAndCancellation() {
        assertEquals(225, slideMillis(-0.5f, -1f, 0f))
        assertEquals(225, slideMillis(0.5f, 0f, 0f))
        assertEquals(113, slideMillis(0.5f, 1f, 2f))
        assertEquals(113, slideMillis(-0.5f, 0f, -2f))
        assertEquals(90, slideMillis(0.99f, 1f, 0f))
        assertEquals(90, slideMillis(-0.8f, 0f, 20f))
    }

    @Test
    fun disabledAnimationsStillCommitAndCancel() {
        val disabled = object : MotionDurationScale { override val scaleFactor = 0f }
        val clock = Clock()
        runBlocking(clock + disabled) {
            val sections = SectionSlider(this, DiarySection)
            sections.select(DictionarySection)
            yield()
            assertEquals(DictionarySection, sections.current)
            assertFalse(sections.busy)
            var selected = date
            val days = DaySlider(date, this, {}, { selected = it })
            days.drag(-0.75f)
            days.release(0f, 0f, cancel = true)
            yield()
            assertEquals(date, selected)
            assertFalse(days.animating)
            days.go("2026-12-05")
            yield()
            assertEquals("2026-12-05", selected)
            assertTrue(clock.frames <= 3)
        }
    }

    @Test
    fun calculationUpdatesPreviewAndOnlyNumericMassSurvivesReopening() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val id = service.saveProduct(ProductInput(null, "Сыр", 200.0, 10.0, 15.0, 1.0, packageGrams = 250.0))
            val args = SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id))
            val add = PortionViewModel(service, args)
            advanceUntilIdle()
            add.onGrams("12,5 + 2 × 3")
            assertEquals("7,4", add.state.value.share)
            assertEquals(37.0, add.state.value.preview?.kcal)
            add.submit()
            advanceUntilIdle()
            val entry = service.loadDay(date).entries.single()
            assertEquals(18.5, entry.portionGrams)
            fun open() = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)))
            val edit = open()
            advanceUntilIdle()
            assertEquals("18,5", edit.state.value.grams)
            for (bad in listOf("50÷0", "50+", "50-51")) {
                edit.onGrams("35×3")
                edit.onGrams(bad)
                assertEquals("", edit.state.value.share)
                assertNull(edit.state.value.preview)
                edit.submit()
                advanceUntilIdle()
                assertTrue(edit.state.value.gramsError != null)
                assertEquals(bad, edit.state.value.grams)
                assertEquals(18.5, service.loadDay(date).entries.single().portionGrams)
            }
            edit.onGrams("35×3")
            assertEquals("42", edit.state.value.share)
            edit.submit()
            advanceUntilIdle()
            val reopened = open()
            val next = PortionViewModel(service, args)
            advanceUntilIdle()
            assertEquals("105", reopened.state.value.grams)
            assertEquals("105", next.state.value.suggestedGrams)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun suggestedMassIsOptionalAndIndependentOfFullPackage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val id = service.saveProduct(ProductInput(null, "Сыр", 200.0, 10.0, 15.0, 1.0, packageGrams = 250.0))
            val args = SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id))
            val vm = PortionViewModel(service, args)
            advanceUntilIdle()
            assertEquals("", vm.state.value.grams)
            assertEquals("100", vm.state.value.suggestedGrams)
            vm.onGrams(requireNotNull(vm.state.value.suggestedGrams))
            assertEquals("40", vm.state.value.share)
            assertEquals(200.0, vm.state.value.preview?.kcal)
            vm.onShare("100")
            assertEquals("250", vm.state.value.grams)
            assertEquals(500.0, vm.state.value.preview?.kcal)
            assertTrue(service.loadDay(date).entries.isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun reopenedPortionUsesLatestAdditionByKindAndIdEvenWhenBackdated() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            var time = 100L
            val service = DiaryService(store, now = { ++time })
            val id = service.saveProduct(ProductInput(null, "Рис", 350.0, 7.0, 1.0, 78.0))
            val first = service.addEntry(date, FoodKind.Product, id, 80.0)
            val last = service.addEntry("2026-12-01", FoodKind.Product, id, 72.25)
            service.updateEntry(first.id, 95.0)
            store.putEntry(first.copy(id = "other", foodId = "other", createdAt = ++time))
            store.putEntry(first.copy(id = "dish", foodKind = FoodKind.Recipe, createdAt = ++time))
            fun open() = PortionViewModel(
                service, SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id)),
                showDayTotals = false,
            )
            val vm = open()
            vm.onGrams("35")
            advanceUntilIdle()
            assertEquals("35", vm.state.value.grams)
            assertEquals("72,25", vm.state.value.suggestedGrams)
            vm.onGrams(requireNotNull(vm.state.value.suggestedGrams))
            assertEquals("72,25", vm.state.value.share)
            service.deleteEntry(last.id)
            val reopened = open()
            advanceUntilIdle()
            assertEquals("95", reopened.state.value.suggestedGrams)
            assertEquals("", reopened.state.value.grams)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun addingRecipeShowsTheSameCompositionAsEditingIt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val product = ProductInput(name = "Рис", kcal = 350.0, protein = 7.0, fat = 1.0, carbs = 78.0)
            val rice = service.saveProduct(product)
            val milk = service.saveProduct(product.copy(name = "Молоко", kcal = 60.0))
            val parts = listOf(RecipeIngredient(rice, 200.0), RecipeIngredient(milk, 399.5))
            val dish = service.saveRecipe(RecipeInput(name = "Каша", ingredients = parts, cookedWeightGrams = 500.0))
            service.archiveFood(FoodKind.Product, milk)
            fun open(kind: FoodKind, id: String) = PortionViewModel(
                service, SavedStateHandle(mapOf("date" to date, "kind" to kind.json, "id" to id)),
            )
            val add = open(FoodKind.Recipe, dish)
            val plain = open(FoodKind.Product, rice)
            advanceUntilIdle()
            assertTrue(add.state.value.ingredients.isEmpty())
            plain.onShare("100")
            assertTrue(plain.state.value.ingredients.isEmpty())
            add.onShare("100")
            assertEquals(listOf(200.0, 399.5), add.state.value.ingredients.map { it.grams })
            add.onGrams("125")
            val rows = add.state.value.ingredients
            assertEquals(listOf("Рис", "Молоко"), rows.map { it.name })
            assertEquals(listOf(50.0, 99.875), rows.map { it.grams })
            add.onGrams("")
            assertTrue(add.state.value.ingredients.isEmpty())
            add.onShare("0")
            assertTrue(add.state.value.ingredients.isEmpty())
            add.onShare("25")
            assertEquals(rows, add.state.value.ingredients)
            assertTrue(service.loadDay(date).entries.isEmpty())
            add.submit()
            advanceUntilIdle()
            val entry = service.loadDay(date).entries.single()
            val edit = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)))
            advanceUntilIdle()
            assertEquals(rows, edit.state.value.ingredients)
            assertEquals(add.state.value.preview, edit.state.value.preview)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun recipeRowsFollowPortionAndSelectionBeforeSave() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val a = service.saveProduct(ProductInput(name = "Яблоко", kcal = 52.0, protein = 1.0, fat = 2.0, carbs = 12.0))
            val b = service.saveProduct(ProductInput(name = "Кефир", kcal = 60.0, protein = 3.0, fat = 4.0, carbs = 5.0))
            val parts = listOf(RecipeIngredient(a, 200.0), RecipeIngredient(b, 399.5))
            val first = service.saveRecipe(RecipeInput(name = "Первое", ingredients = parts, cookedWeightGrams = 500.0))
            val second = service.saveRecipe(RecipeInput(name = "Второе", ingredients = parts.take(1), cookedWeightGrams = 160.0))
            service.addEntry(date, FoodKind.Product, b, 100.0)
            val entry = service.addEntry(date, FoodKind.Recipe, first, 125.0)
            service.archiveFood(FoodKind.Product, a)
            val saved = SavedStateHandle(mapOf("entryId" to entry.id))
            val vm = EntryEditorViewModel(service, saved)
            advanceUntilIdle()
            fun checkRows(fraction: Double) {
                val state = vm.state.value
                val rows = state.ingredients
                assertEquals(listOf("Яблоко", "Кефир"), rows.map { it.name })
                assertEquals(listOf(200.0 * fraction, 399.5 * fraction), rows.map { it.grams })
                assertEquals(Nutrition.scale(Nutrients(52.0, 1.0, 2.0, 12.0), 2 * fraction), rows[0].nutrients)
                assertEquals(Nutrition.scale(Nutrients(60.0, 3.0, 4.0, 5.0), 3.995 * fraction), rows[1].nutrients)
                val total = Nutrition.sum(rows.map { it.nutrients })
                val preview = assertNotNull(state.preview)
                assertEquals(total.kcal, preview.kcal, 1e-9)
                assertEquals(total.protein, preview.protein, 1e-9)
                assertEquals(total.fat, preview.fat, 1e-9)
                assertEquals(total.carbs, preview.carbs, 1e-9)
                assertEquals(60.0, state.dayBase?.kcal)
            }
            checkRows(0.25)
            vm.onShare("100")
            checkRows(1.0)
            vm.onGrams("")
            assertTrue(vm.state.value.ingredients.isEmpty())
            vm.onGrams("125")
            checkRows(0.25)
            vm.onShare("0")
            assertTrue(vm.state.value.ingredients.isEmpty())
            vm.onShare("25")
            checkRows(0.25)
            saved[EntryEditorViewModel.KEY_PICKED] = "recipe:$second"
            advanceUntilIdle()
            assertEquals(50.0, vm.state.value.ingredients.single().grams)
            assertEquals("40", vm.state.value.grams)
            assertEquals(first, service.getEntry(entry.id)?.foodId)
            saved[EntryEditorViewModel.KEY_PICKED] = "product:$b"
            advanceUntilIdle()
            assertTrue(vm.state.value.ingredients.isEmpty())
            vm.submit()
            advanceUntilIdle()
            assertEquals(b, service.getEntry(entry.id)?.foodId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun incompleteOrMissingRecipeKeepsEditableSnapshotWithoutRows() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            val service = DiaryService(store)
            val product = ProductInput(name = "А", kcal = 100.0, protein = 3.0, fat = 4.0, carbs = 5.0)
            val a = service.saveProduct(product)
            val b = service.saveProduct(product.copy(name = "Б"))
            val parts = listOf(RecipeIngredient(a, 50.0), RecipeIngredient(b, 50.0))
            val id = service.saveRecipe(RecipeInput(name = "Блюдо", ingredients = parts, cookedWeightGrams = 100.0))
            val entry = service.addEntry(date, FoodKind.Recipe, id, 100.0)
            store.deleteProduct(b)
            for (missing in listOf(false, true)) {
                if (missing) store.deleteRecipe(id)
                val vm = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)), false)
                advanceUntilIdle()
                assertTrue(vm.state.value.ingredients.isEmpty())
                val grams = if (missing) 35.0 else 50.0
                vm.onGrams(grams.toString())
                assertEquals(grams, vm.state.value.preview?.kcal)
                vm.submit()
                advanceUntilIdle()
                assertEquals(grams, service.getEntry(entry.id)?.portionGrams)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun fullPortionUpdatesBothFormsWithoutSaving() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            val service = DiaryService(store)
            val product = ProductInput(name = "Молоко", kcal = 100.0, protein = 3.0, fat = 4.0, carbs = 5.0)
            val loose = service.saveProduct(product)
            val pack = service.saveProduct(product.copy(name = "Упаковка", packageGrams = 330.0))
            val dish = service.saveRecipe(
                RecipeInput(name = "Блюдо", ingredients = listOf(RecipeIngredient(loose, 640.0)), cookedWeightGrams = 640.0),
            )
            for ((id, mass) in listOf(pack to 330, loose to 100, dish to 640)) {
                val kind = if (id == dish) FoodKind.Recipe else FoodKind.Product
                val args = SavedStateHandle(mapOf("date" to date, "kind" to kind.json, "id" to id))
                val add = PortionViewModel(service, args)
                advanceUntilIdle()
                add.onShare("0")
                add.submit()
                advanceUntilIdle()
                assertNotNull(add.state.value.shareError)
                repeat(2) { add.onShare("100") }
                assertNull(add.state.value.shareError)
                assertEquals(mass.toString(), add.state.value.grams)
                assertEquals(mass.toDouble(), add.state.value.preview?.kcal)
                assertFalse(add.state.value.done)
                add.onGrams((mass / 2).toString())
                assertEquals("50", add.state.value.share)
                advanceUntilIdle()
                assertTrue(store.entriesOn(date).isEmpty())

                val entry = service.addEntry(date, kind, id, 10.0)
                val edit = EntryEditorViewModel(service, SavedStateHandle(mapOf("entryId" to entry.id)))
                advanceUntilIdle()
                edit.onShare("25")
                repeat(2) { edit.onShare("100") }
                advanceUntilIdle()
                assertEquals(mass.toString(), edit.state.value.grams)
                assertEquals(mass.toDouble(), edit.state.value.preview?.kcal)
                assertFalse(edit.state.value.foodChanged)
                assertFalse(edit.state.value.done)
                assertEquals(10.0, store.entriesOn(date).single().portionGrams)
                service.deleteEntry(entry.id)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun forecastExcludesOnlyEditedEntryAndMatchesSavedDay() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val service = DiaryService(InMemoryDiaryStore())
            val food = ProductInput(name = "Сыр", kcal = 300.0, protein = 20.0, fat = 24.0, carbs = 1.0)
            val id = service.saveProduct(food)
            service.addEntry("2026-12-05", FoodKind.Product, id, 100.0)
            service.addEntry(date, FoodKind.Product, id, 550.0)
            val add = PortionViewModel(service, SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id)))
            advanceUntilIdle()
            val base = add.state.value.dayBase
            assertEquals(1650.0, base?.kcal)
            assertNull(add.state.value.preview)
            add.onShare("80")
            val initial = forecastTotal(base, add.state.value.preview)
            assertEquals(1890.0, initial?.kcal)
            add.submit()
            advanceUntilIdle()
            val day = service.loadDay(date).entries
            assertEquals(initial, Nutrition.summarize(day))
            val entry = day.single { it.portionGrams == 80.0 }
            val saved = SavedStateHandle(mapOf("entryId" to entry.id))
            val edit = EntryEditorViewModel(service, saved)
            advanceUntilIdle()
            fun total() = edit.state.value.run { forecastTotal(dayBase, preview) }
            assertEquals(initial, total())
            edit.onGrams("")
            assertEquals(base, total())
            edit.onShare("0")
            assertNull(edit.state.value.preview)
            assertEquals(base, total())
            edit.onShare("100")
            assertEquals(300.0, edit.state.value.preview?.kcal)
            assertEquals(1950.0, total()?.kcal)
            assertEquals(initial, Nutrition.summarize(service.loadDay(date).entries))
            val other = service.saveProduct(food.copy(name = "Другой сыр", kcal = 240.0))
            saved[EntryEditorViewModel.KEY_PICKED] = "product:$other"
            advanceUntilIdle()
            assertEquals(240.0, edit.state.value.preview?.kcal)
            edit.onGrams("125")
            val expected = total()
            assertEquals(1950.0, expected?.kcal)
            edit.submit()
            advanceUntilIdle()
            assertEquals(expected, Nutrition.summarize(service.loadDay(date).entries))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun emptyDayDiffersFromDisabledOrFailedForecast() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = InMemoryDiaryStore()
            var reads = 0
            val service = DiaryService(object : DiaryStore by store {
                override suspend fun entriesOn(date: String) = store.entriesOn(date).also {
                    if (++reads > 1) error("Day unavailable")
                }
            })
            val id = service.saveProduct(ProductInput(name = "Сыр", kcal = 300.0, protein = 20.0, fat = 24.0, carbs = 1.0))
            fun open(enabled: Boolean) = PortionViewModel(
                service, SavedStateHandle(mapOf("date" to date, "kind" to "product", "id" to id)), enabled,
            )
            val empty = open(true)
            advanceUntilIdle()
            assertEquals(Nutrients.Zero, empty.state.value.dayBase)
            for (enabled in listOf(false, true)) {
                val vm = open(enabled)
                advanceUntilIdle()
                assertEquals(if (enabled) 2 else 1, reads)
                vm.onGrams("50")
                val state = vm.state.value
                assertNull(state.dayBase)
                assertEquals(150.0, forecastTotal(state.dayBase, state.preview)?.kcal)
            }
        } finally {
            Dispatchers.resetMain()
        }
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
            assertFalse(vm.consumeAddFeedback())
            assertNotNull(vm.state.value.gramsError)
            vm.onGrams("75")
            vm.submit()
            vm.submit()
            advanceUntilIdle()
            assertTrue(vm.state.value.done)
            vm.submit()
            advanceUntilIdle()
            assertTrue(vm.consumeAddFeedback())
            assertFalse(vm.consumeAddFeedback())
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

package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.LongMotionMillis
import app.kbzhulik.ui.StandardMotionMillis
import app.kbzhulik.ui.LocalNavigationScrollSpare
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test

class PinnedDiaryHeaderTest {
    @get:Rule val ui = createComposeRule()

    private val date = "2026-12-04"
    private val spare = 96.dp
    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
    private fun node(id: Int) = ui.onNodeWithText(text(id))

    private fun show(
        page: () -> DayPage?,
        compact: Boolean = false,
        retry: () -> Unit = {},
        add: () -> Unit = {},
        onEdit: (String) -> Unit = {},
        onRepeat: (List<String>) -> Unit = {},
        onGoalStatistics: () -> Unit = {},
        onPickDate: (String) -> Unit = {},
    ) {
        ui.setContent {
            KbzhulikTheme {
                CompositionLocalProvider(LocalNavigationScrollSpare provides spare) {
                    Box(Modifier.size(360.dp, 720.dp)) {
                        DiaryScreen(
                            state = DiaryUiState(date, date, page()?.let { mapOf(date to it) }.orEmpty()),
                            calendarMarks = { _, _ -> kotlinx.coroutines.flow.flowOf(emptyMap()) },
                            compactCards = compact, onPrepare = {}, onPickDate = onPickDate, onStatistics = {},
                            onGoals = {}, onGoalStatistics = onGoalStatistics,
                            onAdd = add, onEdit = onEdit, onRepeat = onRepeat, onRequestDelete = {}, onCancelDelete = {},
                            onConfirmDelete = {}, onPickWeight = {}, onRetry = retry,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun goalStatisticsClosesCalendarWithoutConfirmingDate() {
        var opened = 0
        show(
            page = { DayPage(emptyList()) },
            onGoalStatistics = { opened++ },
            onPickDate = { error("Unexpected date change to $it") },
        )
        ui.onNodeWithText(DateKeys.formatNumeric(date)).performClick()
        ui.onNodeWithContentDescription(DateKeys.formatLong("2026-12-03")).performClick()
        ui.onNodeWithContentDescription(text(R.string.goal_stats)).performClick()
        ui.runOnIdle { assertEquals(1, opened) }
        node(R.string.diary_pick_confirm).assertDoesNotExist()
        ui.onNodeWithText(DateKeys.formatNumeric(date)).assertIsDisplayed()
    }

    @Test
    fun longPressSelectsAndShortTapOutsideSelectionEdits() {
        val entry = DiaryEntry("1", date, FoodKind.Product, "1", "Рис", 100.0, Nutrients.Zero, 1, 1)
        var edits = 0
        var repeated: List<String>? = null
        show(page = { DayPage(listOf(entry)) }, onEdit = { edits++ }, onRepeat = { repeated = it })
        val card = ui.onNodeWithText(entry.nameSnapshot)
        val original = card.getUnclippedBoundsInRoot()
        val totals = node(R.string.diary_body_mass).getUnclippedBoundsInRoot()
        card.performTouchInput { longClick(center) }
        node(R.string.repeat_today).assertIsDisplayed()
        assertEquals(totals, node(R.string.repeat_count).getUnclippedBoundsInRoot())
        assertEquals(original, card.getUnclippedBoundsInRoot())
        card.performClick()
        node(R.string.repeat_today).assertDoesNotExist()
        assertEquals(original, card.getUnclippedBoundsInRoot())
        card.performClick()
        card.performTouchInput { longClick(center) }
        node(R.string.repeat_today).performClick()
        ui.runOnIdle {
            assertEquals(1, edits)
            assertEquals(listOf(entry.id), repeated)
        }
    }

    @Test
    fun selectionUsesDiaryOrderAndClearsAfterOpeningRepeat() {
        val entries = (1..3).map {
            DiaryEntry("$it", date, FoodKind.Product, "rice", "Рис $it", it * 100.0, Nutrients(101.0, 1.0, 2.0, 3.0), 1, 1)
        }
        var repeated = emptyList<String>()
        show(page = { DayPage(entries) }, compact = true, onRepeat = { repeated = it })
        ui.onNodeWithText("Рис 3").performTouchInput { longClick(center) }
        ui.onNodeWithText("Рис 1").performClick()
        ui.onNodeWithText("404").assertIsDisplayed()
        ui.onNodeWithText("Рис 3").performClick()
        ui.onNodeWithText("Рис 2").performClick()
        node(R.string.repeat_today).performClick()
        ui.runOnIdle { assertEquals(listOf("1", "2"), repeated) }
        node(R.string.repeat_today).assertDoesNotExist()
        node(R.string.diary_body_mass).assertIsDisplayed()
    }

    @Test
    fun selectionFadesBothRowsWithoutMovingTheList() {
        val entry = DiaryEntry("1", date, FoodKind.Product, "1", "Рис", 100.0, Nutrients.Zero, 1, 1)
        show(page = { DayPage(listOf(entry)) })
        val card = ui.onNodeWithText(entry.nameSnapshot)
        val before = card.getUnclippedBoundsInRoot()
        val calendar = ui.onNodeWithText(DateKeys.formatNumeric(date))
        ui.mainClock.autoAdvance = false
        try {
            card.performSemanticsAction(SemanticsActions.OnLongClick)
            ui.mainClock.advanceTimeBy(LongMotionMillis / 2L)
            calendar.assertExists()
            node(R.string.repeat_today).assertExists()
            node(R.string.diary_body_mass).assertExists()
            node(R.string.repeat_count).assertExists()
            assertEquals(before, card.getUnclippedBoundsInRoot())
            ui.mainClock.advanceTimeBy(LongMotionMillis.toLong())
            calendar.assertDoesNotExist()
            card.performClick()
            ui.mainClock.advanceTimeBy(LongMotionMillis / 2L)
            calendar.assertExists()
            node(R.string.repeat_today).assertExists()
            assertEquals(before, card.getUnclippedBoundsInRoot())
        } finally {
            ui.mainClock.autoAdvance = true
        }
        node(R.string.repeat_today).assertDoesNotExist()
        assertEquals(before, card.getUnclippedBoundsInRoot())
    }

    @Test
    fun selectionAndFoodChangesUseTheSameFrames() {
        val day = Nutrients(1300.0, 85.0, 45.0, 140.0)
        val first = Nutrients(250.0, 10.0, 4.0, 30.0)
        val second = Nutrients(850.0, 50.0, 30.0, 90.0)
        var selection by mutableStateOf<Nutrients?>(null)
        var selectedFrame = day
        var foodFrame = day
        ui.setContent {
            val target = selection ?: day
            val selected = displayedTotals(target, enabled = false, selecting = selection != null)
            val added = displayedTotals(target, enabled = true, selecting = false)
            SideEffect {
                selectedFrame = selected
                foodFrame = added
            }
        }
        ui.mainClock.autoAdvance = false
        try {
            for (value in listOf(first, second, null)) {
                ui.runOnIdle { selection = value }
                ui.mainClock.advanceTimeBy(StandardMotionMillis / 2L)
                ui.runOnIdle {
                    assertEquals(foodFrame, selectedFrame)
                    assertTrue(selectedFrame != (value ?: day))
                }
            }
            ui.mainClock.advanceTimeBy(StandardMotionMillis.toLong())
            ui.runOnIdle { assertEquals(day, selectedFrame) }
        } finally {
            ui.mainClock.autoAdvance = true
        }
    }

    private fun checkScroll(compact: Boolean) {
        val entries = (1..15).map { i ->
            DiaryEntry("$i", date, FoodKind.Product, "$i", "Запись $i", 100.0, Nutrients.Zero, 1, 1)
        }
        var edited: String? = null
        show(page = { DayPage(entries, storedWeightKg = 82.4) }, compact = compact, onEdit = { edited = it })
        val mass = node(R.string.diary_body_mass)
        val dateNode = ui.onNodeWithText(DateKeys.formatNumeric(date))
        val massBounds = mass.getUnclippedBoundsInRoot()
        val dateBounds = dateNode.getUnclippedBoundsInRoot()
        val addBounds = node(R.string.diary_add_food).getUnclippedBoundsInRoot()
        // Отступ до 48 dp области кнопки; видимая капсула 40 dp находится внутри неё.
        val touchPadding = (48.dp - (addBounds.bottom - addBounds.top)).coerceAtLeast(0.dp) / 2
        val gap = addBounds.top - touchPadding - massBounds.bottom
        assertTrue(gap in 11.dp..13.dp, "Отступ до кнопки: $gap")

        val list = ui.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(2)
        // Первая запись ушла под итоги, вторая начинается сразу под ними.
        val obscured = ui.onNodeWithText(entries.first().nameSnapshot).getUnclippedBoundsInRoot()
        val x = 40.dp
        val y = massBounds.bottom + 3.dp // Середина закреплённых 6 dp под плашками.
        assertTrue(x in obscured.left..obscured.right && y in obscured.top..obscured.bottom)
        ui.onRoot().performTouchInput { click(Offset(x.toPx(), y.toPx())) }
        ui.runOnIdle { assertEquals(null, edited) }
        ui.onNodeWithText(entries[1].nameSnapshot).performTouchInput { click(center) }
        ui.runOnIdle { assertEquals(entries[1].id, edited) }

        list.performScrollToIndex(entries.size)
        assertEquals(massBounds, mass.getUnclippedBoundsInRoot())
        assertEquals(dateBounds, dateNode.getUnclippedBoundsInRoot())
        val last = ui.onNodeWithText(entries.last().nameSnapshot).getUnclippedBoundsInRoot()
        assertTrue(last.top >= massBounds.bottom)
        assertTrue(last.bottom <= list.getUnclippedBoundsInRoot().bottom - spare + 1.dp)
        list.performScrollToIndex(0)
        assertEquals(addBounds, node(R.string.diary_add_food).getUnclippedBoundsInRoot())
    }

    @Test fun detailedListScrollsBetweenPanels() = checkScroll(compact = false)
    @Test fun compactListScrollsBetweenPanels() = checkScroll(compact = true)

    @Test fun shortListsStayAtRestAndAnOversizeEntryCanBeReadToItsEnd() {
        val entry = DiaryEntry("id", date, FoodKind.Product, "food", "Еда", 100.0, Nutrients.Zero, 1, 1)
        var page by mutableStateOf(DayPage())
        show(page = { page })
        val list = ui.onNode(hasScrollToIndexAction())
        val addBounds = node(R.string.diary_add_food).getUnclippedBoundsInRoot()
        for (size in 0..2) {
            ui.runOnIdle { page = DayPage(List(size) { entry.copy(id = "$it") }) }
            list.performTouchInput { swipeUp() }
            assertEquals(addBounds, node(R.string.diary_add_food).getUnclippedBoundsInRoot())
        }

        val tall = entry.copy(nameSnapshot = "Длинное название ".repeat(120))
        ui.runOnIdle { page = DayPage(listOf(tall)) }
        val card = ui.onNodeWithText(tall.nameSnapshot)
        val headerBottom = node(R.string.diary_body_mass).getUnclippedBoundsInRoot().bottom
        val bottomLimit = list.getUnclippedBoundsInRoot().bottom - spare
        val initial = card.getUnclippedBoundsInRoot()
        assertTrue(initial.top >= headerBottom)
        assertTrue(initial.bottom - initial.top > bottomLimit - headerBottom)
        list.performTouchInput { swipeUp() }
        // Флинг может остановиться до конца очень длинного названия.
        repeat(5) {
            if (card.getUnclippedBoundsInRoot().bottom > bottomLimit + 1.dp) {
                list.performTouchInput { swipeUp() }
            }
        }
        assertTrue(card.getUnclippedBoundsInRoot().bottom <= bottomLimit + 1.dp)
    }

    @Test fun fastPageSkipsLoadingAndAcceptsFirstTap() {
        ui.mainClock.autoAdvance = false
        var page by mutableStateOf<DayPage?>(null)
        var taps = 0
        show(page = { page }, add = { taps++ })
        ui.mainClock.advanceTimeBy(32)
        node(R.string.loading).assertDoesNotExist()
        ui.runOnIdle { page = DayPage() }
        ui.mainClock.advanceTimeBy(48)
        node(R.string.loading).assertDoesNotExist()
        node(R.string.diary_add_food).performTouchInput { click(center) }
        ui.mainClock.autoAdvance = true
        ui.runOnIdle { assertEquals(1, taps) }
    }

    @Test fun failedDayDoesNotShowOldTotalsAndWeightErrorIsMeasured() {
        var page by mutableStateOf<DayPage?>(null)
        show(page = { page }, retry = { page = DayPage() })
        ui.waitUntil(2000) { ui.onAllNodesWithText(text(R.string.loading)).fetchSemanticsNodes().isNotEmpty() }
        node(R.string.loading).assertIsDisplayed()
        node(R.string.diary_body_mass).assertDoesNotExist()
        ui.runOnIdle { page = DayPage(loadFailed = true) }
        node(R.string.diary_read_error).assertIsDisplayed()
        node(R.string.diary_body_mass).assertDoesNotExist()
        node(R.string.retry).performClick()
        node(R.string.diary_empty).assertIsDisplayed()
        val before = node(R.string.diary_add_food).getUnclippedBoundsInRoot()
        ui.runOnIdle { page = DayPage(weightError = R.string.weight_save_failed) }
        val error = node(R.string.weight_save_failed).assertIsDisplayed().getUnclippedBoundsInRoot()
        val after = node(R.string.diary_add_food).getUnclippedBoundsInRoot()
        assertTrue(after.top > before.top && after.top >= error.bottom)
        ui.runOnIdle { page = DayPage() }
        assertEquals(before, node(R.string.diary_add_food).getUnclippedBoundsInRoot())
    }
}
